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

import java.util.HashSet;
import java.util.Set;

import org.jspecify.annotations.NonNull;

import com.helger.annotation.concurrent.Immutable;
import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.diver.api.coord.DVRCoordinate;

/**
 * Finds the VES of a repository that can be offered as base VES (<code>requires</code>) of a new
 * VES. This walks the top-level table of contents, so it works only for repositories that have one
 * and is limited to a maximum number of results (a repository on <code>http</code> or
 * <code>aws-s3</code> would be slow to walk).
 *
 * @author Philip Helger
 */
@Immutable
public final class BaseVESCandidates
{
  /** The maximum number of VESIDs that are collected */
  public static final int MAX_RESULTS = 200;

  private BaseVESCandidates ()
  {}

  private static void _collect (@NonNull final RepositoryEntry aEntry,
                                @NonNull final String sGroupID,
                                @NonNull final Set <String> aVisitedGroups,
                                @NonNull final ICommonsList <String> aResult)
  {
    if (aResult.size () >= MAX_RESULTS || !aVisitedGroups.add (sGroupID))
      return;
    for (final String sArtifactID : RepositoryBrowser.getArtifacts (aEntry, sGroupID))
      for (final RepositoryVersionInfo aVersion : RepositoryBrowser.getVersions (aEntry, sGroupID, sArtifactID))
      {
        if (aResult.size () >= MAX_RESULTS)
          return;
        final DVRCoordinate aCoord = UploadHelper.parseStaticCoordinate (aVersion.getCoordinate ());
        if (RepositoryBrowser.exists (aEntry, aCoord, RepositoryBrowser.FILE_EXT_VES))
          aResult.add (aVersion.getCoordinate ());
      }
    for (final String sSubGroupID : RepositoryBrowser.getSubGroups (aEntry, sGroupID))
      _collect (aEntry, sSubGroupID, aVisitedGroups, aResult);
  }

  /**
   * @param aEntry
   *        The open repository. May not be <code>null</code>.
   * @return The IDs of the VES in the repository as <code>groupID:artifactID:version</code>, at most
   *         {@link #MAX_RESULTS}. Empty if the repository has no top-level table of contents or the
   *         walk failed.
   */
  @NonNull
  @ReturnsMutableCopy
  public static ICommonsList <String> getVESIDs (@NonNull final RepositoryEntry aEntry)
  {
    final ICommonsList <String> ret = new CommonsArrayList <> ();
    if (!aEntry.isOpen () || !RepositoryBrowser.canEnumerate (aEntry))
      return ret;
    try
    {
      final Set <String> aVisited = new HashSet <> ();
      for (final String sGroupID : RepositoryBrowser.getTopLevelGroups (aEntry))
        _collect (aEntry, sGroupID, aVisited, ret);
    }
    catch (final RuntimeException ex)
    {
      // Only a suggestion - the text field still works
    }
    return ret;
  }
}
