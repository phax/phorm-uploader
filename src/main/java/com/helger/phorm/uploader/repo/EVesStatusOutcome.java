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

import com.helger.annotation.Nonempty;

/**
 * The outcome of an operation that changes the status of a VES.
 *
 * @author Philip Helger
 */
public enum EVesStatusOutcome
{
  /** The status was written to the repository */
  CHANGED (true, "Changed"),
  /** The status already had the requested values - nothing was written (like the CLI, no error) */
  UNCHANGED (true, "Nothing changed"),
  /** A precondition is not met or the input is not valid, e.g. the VES does not exist */
  REFUSED (false, "Refused"),
  /** The SHA-256 hash of the status file is not the expected one */
  HASH_MISMATCH (false, "SHA-256 mismatch"),
  /** The status file is larger than the configured maximum */
  TOO_LARGE (false, "Too large"),
  /** The repository does not exist, could not be opened or cannot be written */
  NOT_WRITABLE (false, "Repository not writable"),
  /** The write lock of the repository could not be acquired in time */
  BUSY (false, "Repository busy"),
  /** A technical error occurred */
  ERROR (false, "Error");

  private final boolean m_bSuccess;
  private final String m_sDisplayText;

  EVesStatusOutcome (final boolean bSuccess, @NonNull @Nonempty final String sDisplayText)
  {
    m_bSuccess = bSuccess;
    m_sDisplayText = sDisplayText;
  }

  /**
   * @return <code>true</code> if the operation was executed, also if it changed nothing
   */
  public boolean isSuccess ()
  {
    return m_bSuccess;
  }

  @NonNull
  @Nonempty
  public String getDisplayText ()
  {
    return m_sDisplayText;
  }
}
