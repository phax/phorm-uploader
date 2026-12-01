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

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.concurrent.Immutable;
import com.helger.base.enforce.ValueEnforcer;

/**
 * The resolution of the pseudo versions of a VES in a repository, as the ph-scuba CLI commands
 * <code>ves latest</code>, <code>ves latest-release</code> and <code>ves latest-active</code> do
 * it.
 *
 * @author Philip Helger
 */
@Immutable
public final class VesLatestInfo
{
  private final String m_sGroupID;
  private final String m_sArtifactID;
  private final String m_sLatest;
  private final String m_sLatestRelease;
  private final String m_sLatestActive;
  private final OffsetDateTime m_aCheckDateTime;

  VesLatestInfo (@NonNull final String sGroupID,
                 @NonNull final String sArtifactID,
                 @Nullable final String sLatest,
                 @Nullable final String sLatestRelease,
                 @Nullable final String sLatestActive,
                 @NonNull final OffsetDateTime aCheckDateTime)
  {
    ValueEnforcer.notNull (sGroupID, "GroupID");
    ValueEnforcer.notNull (sArtifactID, "ArtifactID");
    ValueEnforcer.notNull (aCheckDateTime, "CheckDateTime");
    m_sGroupID = sGroupID;
    m_sArtifactID = sArtifactID;
    m_sLatest = sLatest;
    m_sLatestRelease = sLatestRelease;
    m_sLatestActive = sLatestActive;
    m_aCheckDateTime = aCheckDateTime;
  }

  @NonNull
  public String getGroupID ()
  {
    return m_sGroupID;
  }

  @NonNull
  public String getArtifactID ()
  {
    return m_sArtifactID;
  }

  /**
   * @return The VESID of the latest version, including SNAPSHOT versions, or <code>null</code> if
   *         there is none.
   */
  @Nullable
  public String getLatest ()
  {
    return m_sLatest;
  }

  /**
   * @return The VESID of the latest release version (no SNAPSHOT) or <code>null</code> if there is
   *         none.
   */
  @Nullable
  public String getLatestRelease ()
  {
    return m_sLatestRelease;
  }

  /**
   * @return The VESID of the latest version (including SNAPSHOT versions) that is active at the
   *         check date time according to its status, or <code>null</code> if there is none. A
   *         version without status is active.
   */
  @Nullable
  public String getLatestActive ()
  {
    return m_sLatestActive;
  }

  /**
   * @return The point in time for which the latest active version was determined.
   */
  @NonNull
  public OffsetDateTime getCheckDateTime ()
  {
    return m_aCheckDateTime;
  }
}
