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

import com.helger.annotation.Nonempty;
import com.helger.annotation.concurrent.Immutable;
import com.helger.base.enforce.ValueEnforcer;

/**
 * A single version of an artefact as listed in the table of contents of a repository.
 *
 * @author Philip Helger
 */
@Immutable
public final class RepositoryVersionInfo
{
  private final String m_sVersion;
  private final String m_sCoordinate;
  private final OffsetDateTime m_aPublishedDT;
  private final boolean m_bSnapshot;
  private final boolean m_bLatest;
  private final boolean m_bLatestRelease;

  RepositoryVersionInfo (@NonNull @Nonempty final String sVersion,
                         @NonNull @Nonempty final String sCoordinate,
                         @Nullable final OffsetDateTime aPublishedDT,
                         final boolean bSnapshot,
                         final boolean bLatest,
                         final boolean bLatestRelease)
  {
    ValueEnforcer.notEmpty (sVersion, "Version");
    ValueEnforcer.notEmpty (sCoordinate, "Coordinate");
    m_sVersion = sVersion;
    m_sCoordinate = sCoordinate;
    m_aPublishedDT = aPublishedDT;
    m_bSnapshot = bSnapshot;
    m_bLatest = bLatest;
    m_bLatestRelease = bLatestRelease;
  }

  /**
   * @return The version as a string, e.g. <code>1.0.0-SNAPSHOT</code>.
   */
  @NonNull
  @Nonempty
  public String getVersion ()
  {
    return m_sVersion;
  }

  /**
   * @return The coordinate <code>groupID:artifactID:version</code>, exactly as printed by
   *         <code>scuba versions</code>.
   */
  @NonNull
  @Nonempty
  public String getCoordinate ()
  {
    return m_sCoordinate;
  }

  @Nullable
  public OffsetDateTime getPublishedDT ()
  {
    return m_aPublishedDT;
  }

  /**
   * @return <code>true</code> if the version has the qualifier SNAPSHOT (see ADR 0003), so that the
   *         artefact may be overwritten.
   */
  public boolean isSnapshot ()
  {
    return m_bSnapshot;
  }

  public boolean isLatest ()
  {
    return m_bLatest;
  }

  public boolean isLatestRelease ()
  {
    return m_bLatestRelease;
  }
}
