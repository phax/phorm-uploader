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

import java.io.IOException;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.functional.IThrowingSupplier;
import com.helger.base.string.StringHelper;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.diver.repo.ERepoDeletable;
import com.helger.diver.repo.ERepoWritable;
import com.helger.diver.repo.impl.RepoStorageInMemory;
import com.helger.diver.repo.toc.IRepoStorageWithToc;
import com.helger.phive.ves.engine.load.IVESRequirementResolver;
import com.helger.phorm.uploader.config.AppSettings;
import com.helger.phorm.uploader.phorm.PhormService;
import com.helger.phorm.uploader.text.ECommonText;
import com.helger.phorm.uploader.text.EValidateText;
import com.helger.phorm.uploader.text.LocalizedMessage;
import com.helger.scuba.validator.UploadContentValidator;

/**
 * Checks files like the ph-scuba CLI command <code>validate</code>: the content check is selected
 * by the file extension, nothing is written and nothing is audited. If a repository is selected,
 * references in the file are resolved against it; otherwise against an empty repository.
 *
 * @author Philip Helger
 */
public final class ValidateService
{
  private static final Logger LOGGER = LoggerFactory.getLogger (ValidateService.class);

  private final RepositoryRegistry m_aRegistry;
  private final long m_nMaxSize;
  private volatile IVESRequirementResolver m_aRequirementResolver;

  /**
   * Constructor
   *
   * @param aRegistry
   *        The repository registry. May not be <code>null</code>.
   * @param nMaxSize
   *        The maximum size of a file in bytes.
   */
  public ValidateService (@NonNull final RepositoryRegistry aRegistry, final long nMaxSize)
  {
    ValueEnforcer.notNull (aRegistry, "Registry");
    m_aRegistry = aRegistry;
    m_nMaxSize = nMaxSize;
  }

  /**
   * @return A service on the global repository registry with the size limit of the configuration.
   */
  @NonNull
  public static ValidateService createDefault ()
  {
    return new ValidateService (RepositoryRegistry.getInstance (), AppSettings.getUploadMaxSize ())
                                                                                                   .setRequirementResolver (PhormService.getInstance ()
                                                                                                                                        .getRequirementResolver ());
  }

  /**
   * Set the resolver that is used when a VES is checked, so that the rule sets built into phorm can
   * be required.
   *
   * @param aRequirementResolver
   *        The resolver. May be <code>null</code>.
   * @return this for chaining
   */
  @NonNull
  public ValidateService setRequirementResolver (@Nullable final IVESRequirementResolver aRequirementResolver)
  {
    m_aRequirementResolver = aRequirementResolver;
    return this;
  }

  public long getMaxSize ()
  {
    return m_nMaxSize;
  }

  @NonNull
  private static ValidationResult _invalid (@Nullable final String sFileName,
                                            @Nullable final String sFileExt,
                                            @NonNull final LocalizedMessage aMessage,
                                            @Nullable final String sSha256)
  {
    return new ValidationResult (sFileName, sFileExt, false, aMessage, sSha256, new CommonsArrayList <> ());
  }

  @NonNull
  private ValidationResult _check (@NonNull final IRepoStorageWithToc aRepo,
                                   @Nullable final String sFileName,
                                   @NonNull final String sFileExt,
                                   @NonNull final byte [] aContent,
                                   @NonNull final String sSha256)
  {
    final UploadContentValidator aValidator = UploadService.applyRequirementResolver (new UploadContentValidator (aRepo,
                                                                                                                         UploadService.createScubaSettings (false)),
                                                                                      m_aRequirementResolver);
    if (!aValidator.hasValidatorForExtension (sFileExt))
      return _invalid (sFileName, sFileExt, LocalizedMessage.of (EValidateText.MSG_NO_CHECK, sFileExt), sSha256);

    final ICommonsList <String> aDetails = new CommonsArrayList <> ();
    try
    {
      final boolean bValid = UploadService.validateContent (aValidator, sFileExt, aContent, aDetails);
      return new ValidationResult (sFileName,
                                   sFileExt,
                                   bValid,
                                   LocalizedMessage.of (bValid ? EValidateText.MSG_VALID : EValidateText.MSG_NOT_VALID),
                                   sSha256,
                                   aDetails);
    }
    catch (final IOException | RuntimeException ex)
    {
      LOGGER.warn ("Failed to check a file: " + ex.getClass ().getName () + " - " + ex.getMessage ());
      return _invalid (sFileName,
                       sFileExt,
                       LocalizedMessage.of (EValidateText.MSG_COULD_NOT_CHECK, ex.getMessage ()),
                       sSha256);
    }
  }

  /**
   * Check a single file.
   *
   * @param sRepositoryID
   *        The ID of the repository to resolve references against. May be <code>null</code> or
   *        empty to use an empty repository.
   * @param sFileName
   *        The name of the file. Its extension selects the check. May be <code>null</code>.
   * @param nSize
   *        The size of the file in bytes.
   * @param aContentSupplier
   *        The supplier of the content. Only called if the size is within the limit. May not be
   *        <code>null</code>.
   * @return The result. Never <code>null</code>. This method never throws.
   */
  @NonNull
  public ValidationResult validate (@Nullable final String sRepositoryID,
                                    @Nullable final String sFileName,
                                    final long nSize,
                                    @NonNull final IThrowingSupplier <byte [], IOException> aContentSupplier)
  {
    ValueEnforcer.notNull (aContentSupplier, "ContentSupplier");

    try
    {
      final String sFileExt = UploadHelper.getFileExt (sFileName);
      if (sFileExt == null)
        return _invalid (sFileName, null, LocalizedMessage.of (ECommonText.FILE_NO_EXTENSION), null);
      if (nSize > m_nMaxSize)
        return _invalid (sFileName,
                         sFileExt,
                         LocalizedMessage.of (ECommonText.FILE_TOO_LARGE,
                                              Long.toString (nSize),
                                              Long.toString (m_nMaxSize)),
                         null);

      final byte [] aContent = aContentSupplier.get ();
      if (aContent.length > m_nMaxSize)
        return _invalid (sFileName,
                         sFileExt,
                         LocalizedMessage.of (ECommonText.FILE_TOO_LARGE,
                                              Integer.toString (aContent.length),
                                              Long.toString (m_nMaxSize)),
                         null);
      final String sSha256 = UploadHelper.getSha256Hex (aContent);

      if (StringHelper.isEmpty (sRepositoryID))
      {
        // Without a repository, references cannot be resolved against anything
        final IRepoStorageWithToc aEmpty = RepoStorageInMemory.createDefault ("empty",
                                                                              ERepoWritable.WITHOUT_WRITE,
                                                                              ERepoDeletable.WITHOUT_DELETE);
        return _check (aEmpty, sFileName, sFileExt, aContent, sSha256);
      }

      return m_aRegistry.withReadAccess (sRepositoryID,
                                         aEntry -> _check (aEntry.getStorage ().getRepoStorage (),
                                                           sFileName,
                                                           sFileExt,
                                                           aContent,
                                                           sSha256));
    }
    catch (final RepositoryAccessException ex)
    {
      return _invalid (sFileName, null, LocalizedMessage.plain (ex.getMessage ()), null);
    }
    catch (final IOException | RuntimeException ex)
    {
      LOGGER.warn ("Failed to read a file to check: " + ex.getClass ().getName () + " - " + ex.getMessage ());
      return _invalid (sFileName, null, LocalizedMessage.of (ECommonText.FILE_NOT_READ), null);
    }
  }
}
