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

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.concurrent.Immutable;

/**
 * The result of looking up a single artefact (coordinate plus file extension) in a repository.
 *
 * @author Philip Helger
 */
@Immutable
public final class RepositoryArtefactInfo
{
  private final String m_sCoordinate;
  private final String m_sFileExt;
  private final boolean m_bExists;
  private final String m_sSha256Hex;
  private final Boolean m_aStatusExists;

  RepositoryArtefactInfo (@NonNull final String sCoordinate,
                          @NonNull final String sFileExt,
                          final boolean bExists,
                          @Nullable final String sSha256Hex,
                          @Nullable final Boolean aStatusExists)
  {
    m_sCoordinate = sCoordinate;
    m_sFileExt = sFileExt;
    m_bExists = bExists;
    m_sSha256Hex = sSha256Hex;
    m_aStatusExists = aStatusExists;
  }

  @NonNull
  public String getCoordinate ()
  {
    return m_sCoordinate;
  }

  /**
   * @return The file extension including the leading dot.
   */
  @NonNull
  public String getFileExt ()
  {
    return m_sFileExt;
  }

  public boolean isExisting ()
  {
    return m_bExists;
  }

  /**
   * @return The lower case hex encoded SHA-256 value as stored in the repository (the
   *         <code>.sha256</code> file) or <code>null</code> if there is none.
   */
  @Nullable
  public String getSha256Hex ()
  {
    return m_sSha256Hex;
  }

  /**
   * @return Only for VES files (<code>.ves</code>): whether a <code>.status</code> file exists.
   *         <code>null</code> for all other file extensions.
   */
  @Nullable
  public Boolean getStatusExists ()
  {
    return m_aStatusExists;
  }
}
