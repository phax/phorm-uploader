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

import com.helger.annotation.Nonnegative;
import com.helger.annotation.concurrent.Immutable;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.functional.IThrowingSupplier;

/**
 * The request to upload a single file to a repository, or to check that without uploading. The
 * content is provided by a supplier, so that a file that is too large is rejected without reading
 * it.
 *
 * @author Philip Helger
 */
@Immutable
public final class UploadRequest
{
  private final String m_sRepositoryID;
  private final String m_sCoordinate;
  private final String m_sFileName;
  private final long m_nSize;
  private final IThrowingSupplier <byte [], IOException> m_aContentSupplier;
  private final String m_sExpectedSha256;
  private final boolean m_bDryRun;
  private final boolean m_bAllowVESFile;

  /**
   * Constructor for a request that cannot upload a VES file (<code>.ves</code>).
   *
   * @param sRepositoryID
   *        The ID of the target repository. May be <code>null</code> if not selected.
   * @param sCoordinate
   *        The coordinate in the form <code>groupID:artifactID:version[:classifier]</code>. May be
   *        <code>null</code> if not provided.
   * @param sFileName
   *        The name of the file. Its extension selects the content check and is part of the
   *        repository key. May be <code>null</code> if not provided.
   * @param nSize
   *        The size of the file in bytes.
   * @param aContentSupplier
   *        The supplier of the content. Only called if the size is within the limit. May not be
   *        <code>null</code>.
   * @param sExpectedSha256
   *        The optional hex encoded SHA-256 hash value the content must have. May be
   *        <code>null</code> or empty.
   * @param bDryRun
   *        <code>true</code> to only check and not write anything.
   */
  public UploadRequest (@Nullable final String sRepositoryID,
                        @Nullable final String sCoordinate,
                        @Nullable final String sFileName,
                        @Nonnegative final long nSize,
                        @NonNull final IThrowingSupplier <byte [], IOException> aContentSupplier,
                        @Nullable final String sExpectedSha256,
                        final boolean bDryRun)
  {
    this (sRepositoryID, sCoordinate, sFileName, nSize, aContentSupplier, sExpectedSha256, bDryRun, false);
  }

  /**
   * Constructor
   *
   * @param sRepositoryID
   *        The ID of the target repository. May be <code>null</code> if not selected.
   * @param sCoordinate
   *        The coordinate in the form <code>groupID:artifactID:version[:classifier]</code>. May be
   *        <code>null</code> if not provided.
   * @param sFileName
   *        The name of the file. Its extension selects the content check and is part of the
   *        repository key. May be <code>null</code> if not provided.
   * @param nSize
   *        The size of the file in bytes.
   * @param aContentSupplier
   *        The supplier of the content. Only called if the size is within the limit. May not be
   *        <code>null</code>.
   * @param sExpectedSha256
   *        The optional hex encoded SHA-256 hash value the content must have. May be
   *        <code>null</code> or empty.
   * @param bDryRun
   *        <code>true</code> to only check and not write anything.
   * @param bAllowVESFile
   *        <code>true</code> to allow a VES file (<code>.ves</code>). This is only for the guided
   *        wizards that generate the VES themselves; a hand-written VES is not uploaded
   *        (<code>ves add FILE</code> is postponed). A <code>.status</code> file is never accepted.
   */
  public UploadRequest (@Nullable final String sRepositoryID,
                        @Nullable final String sCoordinate,
                        @Nullable final String sFileName,
                        @Nonnegative final long nSize,
                        @NonNull final IThrowingSupplier <byte [], IOException> aContentSupplier,
                        @Nullable final String sExpectedSha256,
                        final boolean bDryRun,
                        final boolean bAllowVESFile)
  {
    ValueEnforcer.isGE0 (nSize, "Size");
    ValueEnforcer.notNull (aContentSupplier, "ContentSupplier");
    m_sRepositoryID = sRepositoryID;
    m_sCoordinate = sCoordinate;
    m_sFileName = sFileName;
    m_nSize = nSize;
    m_aContentSupplier = aContentSupplier;
    m_sExpectedSha256 = sExpectedSha256;
    m_bDryRun = bDryRun;
    m_bAllowVESFile = bAllowVESFile;
  }

  @Nullable
  public String getRepositoryID ()
  {
    return m_sRepositoryID;
  }

  @Nullable
  public String getCoordinate ()
  {
    return m_sCoordinate;
  }

  @Nullable
  public String getFileName ()
  {
    return m_sFileName;
  }

  @Nonnegative
  public long getSize ()
  {
    return m_nSize;
  }

  @NonNull
  public IThrowingSupplier <byte [], IOException> getContentSupplier ()
  {
    return m_aContentSupplier;
  }

  @Nullable
  public String getExpectedSha256 ()
  {
    return m_sExpectedSha256;
  }

  public boolean isDryRun ()
  {
    return m_bDryRun;
  }

  /**
   * @return <code>true</code> if a VES file (<code>.ves</code>) may be uploaded with this request.
   */
  public boolean isAllowVESFile ()
  {
    return m_bAllowVESFile;
  }
}
