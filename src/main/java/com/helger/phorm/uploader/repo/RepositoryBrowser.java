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

import java.time.OffsetDateTime;
import java.util.Map;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.annotation.Nonempty;
import com.helger.annotation.concurrent.Immutable;
import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.string.StringHelper;
import com.helger.base.string.StringHex;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.diver.api.coord.DVRCoordinate;
import com.helger.diver.api.version.DVRVersion;
import com.helger.diver.repo.RepoStorageKeyOfArtefact;
import com.helger.diver.repo.config.ConfiguredRepoStorage;
import com.helger.diver.repo.toc.IRepoStorageWithToc;
import com.helger.diver.repo.toc.IRepoTopTocService;
import com.helger.diver.repo.toc.RepoToc;

/**
 * Read-only access to the contents of an opened repository. The methods use exactly the same
 * ph-diver calls as the ph-scuba commands <code>versions</code> and <code>exists</code>. Nothing is
 * ever written. All exceptions carry texts that are safe to show to the user.
 *
 * @author Philip Helger
 */
@Immutable
public final class RepositoryBrowser
{
  /** The file extension of VES files */
  public static final String FILE_EXT_VES = ".ves";
  /** The file extension of VES status files (same value as <code>VESLoader.FILE_EXT_STATUS</code>) */
  public static final String FILE_EXT_STATUS = ".status";

  private static final Logger LOGGER = LoggerFactory.getLogger (RepositoryBrowser.class);

  private RepositoryBrowser ()
  {}

  @NonNull
  private static ConfiguredRepoStorage _getStorage (@NonNull final RepositoryEntry aEntry)
  {
    ValueEnforcer.notNull (aEntry, "Entry");
    final ConfiguredRepoStorage ret = aEntry.getStorage ();
    if (ret == null)
      throw new RepositoryBrowseException ("The repository '" + aEntry.getID () + "' is not available.");
    return ret;
  }

  @NonNull
  private static RepositoryBrowseException _wrap (@NonNull final RepositoryEntry aEntry,
                                                  @NonNull final RuntimeException ex)
  {
    // Only the class name - the message may contain locations
    LOGGER.warn ("Failed to read from repository '" + aEntry.getID () + "': " + ex.getClass ().getSimpleName ());
    return new RepositoryBrowseException ("Failed to read from the repository '" + aEntry.getID () + "'.");
  }

  /**
   * @param aEntry
   *        The repository. May not be <code>null</code>.
   * @return <code>true</code> if the groups and artifacts of the repository can be listed, which
   *         requires a top-level table of contents (<code>toptoc</code> in the repository
   *         configuration).
   */
  public static boolean canEnumerate (@NonNull final RepositoryEntry aEntry)
  {
    final ConfiguredRepoStorage aStorage = aEntry.getStorage ();
    return aStorage != null && aStorage.hasTopTocService ();
  }

  @NonNull
  private static IRepoTopTocService _getTopToc (@NonNull final RepositoryEntry aEntry)
  {
    final IRepoTopTocService ret = _getStorage (aEntry).getTopTocService ();
    if (ret == null)
      throw new RepositoryBrowseException ("The repository '" +
                                           aEntry.getID () +
                                           "' has no top-level table of contents, so groups and artifacts cannot be listed.");
    return ret;
  }

  /**
   * @param aEntry
   *        The repository. May not be <code>null</code>.
   * @return The names of all top level groups, sorted.
   */
  @NonNull
  @ReturnsMutableCopy
  public static ICommonsList <String> getTopLevelGroups (@NonNull final RepositoryEntry aEntry)
  {
    final IRepoTopTocService aTopToc = _getTopToc (aEntry);
    try
    {
      return new CommonsArrayList <> (aTopToc.getAllTopLevelGroupNames ());
    }
    catch (final RuntimeException ex)
    {
      throw _wrap (aEntry, ex);
    }
  }

  /**
   * @param aEntry
   *        The repository. May not be <code>null</code>.
   * @param sGroupID
   *        The group ID. May neither be <code>null</code> nor empty.
   * @return The absolute names of the direct sub groups of the group.
   */
  @NonNull
  @ReturnsMutableCopy
  public static ICommonsList <String> getSubGroups (@NonNull final RepositoryEntry aEntry,
                                                    @NonNull @Nonempty final String sGroupID)
  {
    final IRepoTopTocService aTopToc = _getTopToc (aEntry);
    try
    {
      return new CommonsArrayList <> (aTopToc.getAllAbsoluteSubGroupNames (sGroupID));
    }
    catch (final RuntimeException ex)
    {
      throw _wrap (aEntry, ex);
    }
  }

  /**
   * @param aEntry
   *        The repository. May not be <code>null</code>.
   * @param sGroupID
   *        The group ID. May neither be <code>null</code> nor empty.
   * @return The names of the artifacts directly in the group.
   */
  @NonNull
  @ReturnsMutableCopy
  public static ICommonsList <String> getArtifacts (@NonNull final RepositoryEntry aEntry,
                                                    @NonNull @Nonempty final String sGroupID)
  {
    final IRepoTopTocService aTopToc = _getTopToc (aEntry);
    try
    {
      return new CommonsArrayList <> (aTopToc.getAllArtefacts (sGroupID));
    }
    catch (final RuntimeException ex)
    {
      throw _wrap (aEntry, ex);
    }
  }

  /**
   * List all versions of an artefact, in ascending order, like <code>scuba versions</code>.
   *
   * @param aEntry
   *        The repository. May not be <code>null</code>.
   * @param sGroupID
   *        The group ID. May neither be <code>null</code> nor empty.
   * @param sArtifactID
   *        The artifact ID. May neither be <code>null</code> nor empty.
   * @return An empty list if the repository contains no version of the artefact.
   */
  @NonNull
  @ReturnsMutableCopy
  public static ICommonsList <RepositoryVersionInfo> getVersions (@NonNull final RepositoryEntry aEntry,
                                                                  @NonNull @Nonempty final String sGroupID,
                                                                  @NonNull @Nonempty final String sArtifactID)
  {
    ValueEnforcer.notEmpty (sGroupID, "GroupID");
    ValueEnforcer.notEmpty (sArtifactID, "ArtifactID");
    final IRepoStorageWithToc aRepo = _getStorage (aEntry).getRepoStorage ();

    final ICommonsList <RepositoryVersionInfo> ret = new CommonsArrayList <> ();
    try
    {
      final RepoToc aToc = aRepo.readTocModel (sGroupID, sArtifactID);
      if (aToc != null && aToc.getVersionCount () > 0)
      {
        final DVRVersion aLatest = aToc.getLatestVersion ();
        final DVRVersion aLatestRelease = aToc.getLatestReleaseVersion ();
        for (final Map.Entry <DVRVersion, OffsetDateTime> aVersion : aToc.getAllVersions ().entrySet ())
        {
          final DVRVersion aVer = aVersion.getKey ();
          ret.add (new RepositoryVersionInfo (aVer.getAsString (),
                                              new DVRCoordinate (sGroupID, sArtifactID, aVer).getAsSingleID (),
                                              aVersion.getValue (),
                                              aVer.isStaticSnapshotVersion (),
                                              aVer.equals (aLatest),
                                              aVer.equals (aLatestRelease)));
        }
      }
    }
    catch (final RuntimeException ex)
    {
      throw _wrap (aEntry, ex);
    }
    return ret;
  }

  /**
   * Normalize a file extension: a missing leading dot is added, like <code>scuba exists</code>
   * does.
   *
   * @param sFileExt
   *        The file extension. May be <code>null</code>.
   * @return <code>null</code> if the extension is empty.
   */
  @Nullable
  public static String normalizeFileExt (@Nullable final String sFileExt)
  {
    final String sTrimmed = StringHelper.trim (sFileExt);
    if (StringHelper.isEmpty (sTrimmed) || ".".equals (sTrimmed))
      return null;
    return StringHelper.startsWith (sTrimmed, '.') ? sTrimmed : "." + sTrimmed;
  }

  /**
   * Parse a coordinate like <code>scuba exists</code> does: it must be a valid coordinate with a
   * static version.
   *
   * @param sCoordinate
   *        <code>groupID:artifactID:version[:classifier]</code>. May be <code>null</code>.
   * @return <code>null</code> if it is invalid or uses a pseudo version.
   */
  @Nullable
  public static DVRCoordinate parseStaticCoordinate (@Nullable final String sCoordinate)
  {
    final DVRCoordinate ret = DVRCoordinate.parseOrNull (sCoordinate);
    if (ret == null || !ret.getVersionObj ().isStaticVersion ())
      return null;
    return ret;
  }

  /**
   * Check the existence of an artefact, like <code>scuba exists</code>.
   *
   * @param aEntry
   *        The repository. May not be <code>null</code>.
   * @param aCoordinate
   *        The coordinate with a static version. May not be <code>null</code>.
   * @param sFileExt
   *        The file extension with leading dot. May neither be <code>null</code> nor empty.
   * @return <code>true</code> if it exists.
   */
  public static boolean exists (@NonNull final RepositoryEntry aEntry,
                                @NonNull final DVRCoordinate aCoordinate,
                                @NonNull @Nonempty final String sFileExt)
  {
    final IRepoStorageWithToc aRepo = _getStorage (aEntry).getRepoStorage ();
    try
    {
      return aRepo.exists (RepoStorageKeyOfArtefact.of (aCoordinate, sFileExt));
    }
    catch (final RuntimeException ex)
    {
      throw _wrap (aEntry, ex);
    }
  }

  /**
   * Look up an artefact: existence, the stored SHA-256 value and for VES files whether a status
   * file exists. The payload itself is never read, so this is cheap also for remote repositories.
   *
   * @param aEntry
   *        The repository. May not be <code>null</code>.
   * @param aCoordinate
   *        The coordinate with a static version. May not be <code>null</code>.
   * @param sFileExt
   *        The file extension with leading dot. May neither be <code>null</code> nor empty.
   * @return Never <code>null</code>.
   */
  @NonNull
  public static RepositoryArtefactInfo lookup (@NonNull final RepositoryEntry aEntry,
                                               @NonNull final DVRCoordinate aCoordinate,
                                               @NonNull @Nonempty final String sFileExt)
  {
    final IRepoStorageWithToc aRepo = _getStorage (aEntry).getRepoStorage ();
    try
    {
      final RepoStorageKeyOfArtefact aKey = RepoStorageKeyOfArtefact.of (aCoordinate, sFileExt);
      final boolean bExists = aRepo.exists (aKey);
      String sHash = null;
      if (bExists)
      {
        final byte [] aHash = aRepo.readHashValue (aKey);
        if (aHash != null)
          sHash = StringHex.getHexEncoded (aHash);
      }
      Boolean aStatusExists = null;
      if (bExists && FILE_EXT_VES.equals (sFileExt))
        aStatusExists = Boolean.valueOf (aRepo.exists (RepoStorageKeyOfArtefact.of (aCoordinate, FILE_EXT_STATUS)));
      return new RepositoryArtefactInfo (aCoordinate.getAsSingleID (), sFileExt, bExists, sHash, aStatusExists);
    }
    catch (final RuntimeException ex)
    {
      throw _wrap (aEntry, ex);
    }
  }
}
