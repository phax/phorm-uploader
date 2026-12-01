/*
 * Copyright (C) 2026 Philip Helger (www.helger.com)
 * philip[at]helger[dot]com
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *         http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.helger.phorm.uploader.repo;

import java.io.File;
import java.net.URI;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.util.Locale;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.annotation.concurrent.Immutable;
import com.helger.base.string.StringHelper;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.config.IConfig;
import com.helger.diagnostics.error.IError;
import com.helger.diagnostics.error.list.ErrorList;
import com.helger.diver.repo.config.ConfiguredRepoStorage;
import com.helger.diver.repo.config.RepoStorageConfig;
import com.helger.diver.repo.config.RepoStorageConfigReader;
import com.helger.diver.repo.config.RepoStorageDefinition;
import com.helger.diver.repo.config.RepoStorageFactoryHelper;
import com.helger.diver.repo.config.RepoStorageFactoryLocalFileSystem;
import com.helger.diver.repo.config.RepoStorageFactoryRegistry;
import com.helger.diver.repo.http.RepoStorageFactoryHttp;
import com.helger.diver.repo.s3.RepoStorageFactoryS3;
import com.helger.phorm.uploader.text.ERepositoryText;
import com.helger.phorm.uploader.text.LocalizedMessage;

/**
 * Reads a ph-diver repository configuration file and opens all repositories in it. A repository
 * that cannot be opened does not prevent the other repositories from being opened. Nothing is
 * written: a local file system repository that does not exist is not created. All repositories are
 * opened as the command line client of ph-scuba does it: never deletable, with hash verification.
 *
 * @author Philip Helger
 */
@Immutable
public final class RepositoryLoader
{
  private static final Logger LOGGER = LoggerFactory.getLogger (RepositoryLoader.class);

  private RepositoryLoader ()
  {}

  /**
   * @param aConfig
   *        The configuration to resolve secrets from. May not be <code>null</code>.
   * @return A new factory registry with the repository types <code>localfs</code>,
   *         <code>http</code> and <code>aws-s3</code>.
   */
  @NonNull
  static RepoStorageFactoryRegistry createFactoryRegistry (@NonNull final IConfig aConfig)
  {
    final RepoStorageFactoryRegistry ret = RepoStorageFactoryRegistry.createDefault ();
    ret.registerFactory (new RepoStorageFactoryHttp (aConfig));
    ret.registerFactory (new RepoStorageFactoryS3 ());
    return ret;
  }

  @NonNull
  private static ICommonsList <LocalizedMessage> _getTexts (@NonNull final ErrorList aErrorList, final boolean bErrors)
  {
    // The texts of the libraries are not translated
    final ICommonsList <LocalizedMessage> ret = new CommonsArrayList <> ();
    for (final IError aError : aErrorList)
      if (aError.isError () == bErrors)
        ret.add (LocalizedMessage.plain (aError.getErrorText (Locale.ROOT)));
    return ret;
  }

  /**
   * Remove everything from an URL that may contain secrets: the user info, the query and the
   * fragment.
   */
  @Nullable
  private static String _getSafeURL (@Nullable final String sURL)
  {
    if (StringHelper.isEmpty (sURL))
      return null;
    try
    {
      final URI aURI = new URI (sURL);
      if (aURI.getScheme () == null || aURI.getHost () == null)
        return "(invalid URL)";
      return new URI (aURI.getScheme (), null, aURI.getHost (), aURI.getPort (), aURI.getPath (), null, null)
                                                                                                             .toString ();
    }
    catch (final Exception ex)
    {
      return "(invalid URL)";
    }
  }

  /**
   * @return The location of the repository without secrets. May be <code>null</code>.
   */
  @Nullable
  private static String _getLocation (@NonNull final RepoStorageDefinition aDefinition)
  {
    final String sType = aDefinition.getType ();
    if (RepoStorageFactoryLocalFileSystem.TYPE.equals (sType))
    {
      final String sBaseDir = RepoStorageFactoryHelper.getPropertyOrNull (aDefinition,
                                                                          RepoStorageFactoryLocalFileSystem.PROPERTY_BASEDIR);
      return sBaseDir == null ? null : aDefinition.getResolvedFile (sBaseDir).getAbsolutePath ();
    }
    if (RepoStorageFactoryHttp.TYPE.equals (sType))
      return _getSafeURL (RepoStorageFactoryHelper.getPropertyOrNull (aDefinition,
                                                                      RepoStorageFactoryHttp.PROPERTY_URL));
    if (RepoStorageFactoryS3.TYPE.equals (sType))
    {
      final String sBucket = RepoStorageFactoryHelper.getPropertyOrNull (aDefinition,
                                                                         RepoStorageFactoryS3.PROPERTY_BUCKET);
      if (sBucket == null)
        return null;
      final String sPrefix = RepoStorageFactoryHelper.getPropertyOrNull (aDefinition,
                                                                         RepoStorageFactoryS3.PROPERTY_PREFIX);
      final String sEndpoint = _getSafeURL (RepoStorageFactoryHelper.getPropertyOrNull (aDefinition,
                                                                                        RepoStorageFactoryS3.PROPERTY_ENDPOINT));
      return "s3://" +
             sBucket +
             (sPrefix == null ? "" : "/" + sPrefix) +
             (sEndpoint == null ? "" : " (endpoint " + sEndpoint + ")");
    }
    return null;
  }

  @NonNull
  private static RepositoryEntry _failed (@NonNull final RepoStorageDefinition aDefinition,
                                          @Nullable final String sLocation,
                                          @NonNull final ICommonsList <LocalizedMessage> aErrors,
                                          @NonNull final ICommonsList <LocalizedMessage> aWarnings)
  {
    return new RepositoryEntry (aDefinition.getID (),
                                aDefinition.getType (),
                                sLocation,
                                aDefinition.getWritable ().isWriteEnabled (),
                                ERepositoryAccess.NO,
                                ERepositoryAccess.NO,
                                aErrors,
                                aWarnings,
                                null);
  }

  @NonNull
  private static RepositoryEntry _open (@NonNull final RepoStorageDefinition aSrcDefinition,
                                        @NonNull final RepoStorageFactoryRegistry aFactoryRegistry)
  {
    final String sRepoID = aSrcDefinition.getID ();
    final String sLocation = _getLocation (aSrcDefinition);
    final ICommonsList <LocalizedMessage> aErrors = new CommonsArrayList <> ();
    final ICommonsList <LocalizedMessage> aWarnings = new CommonsArrayList <> ();

    // The uploader never deletes and always verifies the hash (as the ph-scuba CLI)
    final RepoStorageDefinition aDefinition = RepoStorageDefinition.builder (aSrcDefinition)
                                                                   .deletable (false)
                                                                   .verifyHash (true)
                                                                   .build ();
    final boolean bWritableConfigured = aDefinition.getWritable ().isWriteEnabled ();

    // The factory creates a missing base directory of a local file system repository - never do
    // that, because that would be a write and would hide a typo
    final boolean bIsLocalFS = RepoStorageFactoryLocalFileSystem.TYPE.equals (aDefinition.getType ());
    File aLocalDir = null;
    if (bIsLocalFS)
    {
      final String sBaseDir = RepoStorageFactoryHelper.getPropertyOrNull (aDefinition,
                                                                          RepoStorageFactoryLocalFileSystem.PROPERTY_BASEDIR);
      if (sBaseDir != null)
      {
        aLocalDir = aDefinition.getResolvedFile (sBaseDir);
        if (!aLocalDir.exists ())
        {
          aErrors.add (LocalizedMessage.of (ERepositoryText.ERR_BASE_DIR_MISSING, aLocalDir.getAbsolutePath ()));
          return _failed (aDefinition, sLocation, aErrors, aWarnings);
        }
      }
    }

    final ErrorList aErrorList = new ErrorList ();
    ICommonsList <ConfiguredRepoStorage> aStorages = new CommonsArrayList <> ();
    try
    {
      aStorages = new RepoStorageConfig (new CommonsArrayList <> (aDefinition)).createAllRepoStorages (aFactoryRegistry,
                                                                                                       aErrorList);
    }
    catch (final Exception ex)
    {
      LOGGER.warn ("Failed to open repository '" + sRepoID + "': " + ex.getClass ().getName ());
      aErrors.add (LocalizedMessage.of (ERepositoryText.ERR_OPEN_FAILED, ex.getMessage ()));
    }
    aErrors.addAll (_getTexts (aErrorList, true));
    aWarnings.addAll (_getTexts (aErrorList, false));

    if (aStorages.isEmpty () || aErrors.isNotEmpty ())
    {
      // Don't leak a storage that was created despite errors
      aStorages.forEach (ConfiguredRepoStorage::close);
      if (aErrors.isEmpty ())
        aErrors.add (LocalizedMessage.of (ERepositoryText.ERR_NOT_OPENED));
      LOGGER.warn ("Repository '" + sRepoID + "' is not available");
      return _failed (aDefinition, sLocation, aErrors, aWarnings);
    }

    final ConfiguredRepoStorage aStorage = aStorages.getFirstOrNull ();
    final ERepositoryAccess eReadable;
    final ERepositoryAccess eWritable;
    if (aLocalDir != null)
    {
      // Local file system: the operating system tells
      eReadable = Files.isReadable (aLocalDir.toPath ()) ? ERepositoryAccess.YES : ERepositoryAccess.NO;
      if (!bWritableConfigured)
        eWritable = ERepositoryAccess.NO;
      else
        if (Files.isWritable (aLocalDir.toPath ()))
          eWritable = ERepositoryAccess.YES;
        else
        {
          eWritable = ERepositoryAccess.NO;
          aWarnings.add (LocalizedMessage.of (ERepositoryText.WARN_DIR_NOT_WRITABLE));
        }
    }
    else
    {
      // Network repositories are not accessed while loading the configuration
      eReadable = ERepositoryAccess.UNKNOWN;
      eWritable = bWritableConfigured ? ERepositoryAccess.UNKNOWN : ERepositoryAccess.NO;
    }
    return new RepositoryEntry (sRepoID,
                                aDefinition.getType (),
                                sLocation,
                                bWritableConfigured,
                                eReadable,
                                eWritable,
                                aErrors,
                                aWarnings,
                                aStorage);
  }

  /**
   * Read the repository configuration file and open all repositories.
   *
   * @param sConfigFileRaw
   *        The path of the repository configuration file. May be <code>null</code> or empty if no
   *        file is configured. A relative path is resolved against the working directory.
   * @param aConfig
   *        The configuration to resolve secrets (password keys etc.) from. May not be
   *        <code>null</code>.
   * @return The result. Never <code>null</code>. Does not throw because of a broken configuration.
   */
  @NonNull
  public static RepositoryLoadResult load (@Nullable final String sConfigFileRaw, @NonNull final IConfig aConfig)
  {
    final String sConfigFile = StringHelper.trim (sConfigFileRaw);
    final LocalDateTime aNow = LocalDateTime.now ();
    final ICommonsList <LocalizedMessage> aGlobalErrors = new CommonsArrayList <> ();
    final ICommonsList <RepositoryEntry> aEntries = new CommonsArrayList <> ();

    if (StringHelper.isEmpty (sConfigFile))
    {
      LOGGER.info ("No repository configuration file is configured");
      return new RepositoryLoadResult (null, aGlobalErrors, aEntries, aNow);
    }

    final File aFile = new File (sConfigFile);
    if (!aFile.isFile ())
    {
      aGlobalErrors.add (LocalizedMessage.of (ERepositoryText.ERR_CONFIG_FILE_MISSING, sConfigFile));
      LOGGER.error (aGlobalErrors.getFirstOrNull ().getEnglish ());
      return new RepositoryLoadResult (sConfigFile, aGlobalErrors, aEntries, aNow);
    }

    final ErrorList aReadErrors = new ErrorList ();
    RepoStorageConfig aRepoConfig = null;
    try
    {
      aRepoConfig = RepoStorageConfigReader.read (aFile, aReadErrors);
    }
    catch (final Exception ex)
    {
      aGlobalErrors.add (LocalizedMessage.of (ERepositoryText.ERR_CONFIG_READ_FAILED, ex.getMessage ()));
    }
    aGlobalErrors.addAll (_getTexts (aReadErrors, true));
    if (aRepoConfig == null || aGlobalErrors.isNotEmpty ())
    {
      if (aGlobalErrors.isEmpty ())
        aGlobalErrors.add (LocalizedMessage.of (ERepositoryText.ERR_CONFIG_FILE_READ_FAILED, sConfigFile));
      LOGGER.error ("Failed to read the repository configuration file '" + sConfigFile + "'");
      return new RepositoryLoadResult (sConfigFile, aGlobalErrors, aEntries, aNow);
    }

    final RepoStorageFactoryRegistry aFactoryRegistry = createFactoryRegistry (aConfig);
    // The XML Schema ensures that the repository IDs are unique
    for (final RepoStorageDefinition aDefinition : aRepoConfig.getAllDefinitions ())
      aEntries.add (_open (aDefinition, aFactoryRegistry));
    LOGGER.info ("Read the repository configuration file '" +
                 sConfigFile +
                 "' with " +
                 aEntries.size () +
                 " repositories, of which " +
                 aEntries.getCount (RepositoryEntry::isOpen) +
                 " are open");
    return new RepositoryLoadResult (sConfigFile, aGlobalErrors, aEntries, aNow);
  }
}
