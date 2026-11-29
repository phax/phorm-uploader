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

import java.util.Locale;

import org.jspecify.annotations.NonNull;

import com.helger.annotation.Nonempty;
import com.helger.phorm.uploader.config.CApp;
import com.helger.phorm.uploader.text.EVesStatusText;

/**
 * The outcome of an operation that changes the status of a VES.
 *
 * @author Philip Helger
 */
public enum EVesStatusOutcome
{
  /** The status was written to the repository */
  CHANGED (true, EVesStatusText.OUTCOME_CHANGED),
  /** The status already had the requested values - nothing was written (like the CLI, no error) */
  UNCHANGED (true, EVesStatusText.OUTCOME_UNCHANGED),
  /** A precondition is not met or the input is not valid, e.g. the VES does not exist */
  REFUSED (false, EVesStatusText.OUTCOME_REFUSED),
  /** The SHA-256 hash of the status file is not the expected one */
  HASH_MISMATCH (false, EVesStatusText.OUTCOME_HASH_MISMATCH),
  /** The status file is larger than the configured maximum */
  TOO_LARGE (false, EVesStatusText.OUTCOME_TOO_LARGE),
  /** The repository does not exist, could not be opened or cannot be written */
  NOT_WRITABLE (false, EVesStatusText.OUTCOME_NOT_WRITABLE),
  /** The write lock of the repository could not be acquired in time */
  BUSY (false, EVesStatusText.OUTCOME_BUSY),
  /** A technical error occurred */
  ERROR (false, EVesStatusText.OUTCOME_ERROR);

  private final boolean m_bSuccess;
  private final EVesStatusText m_eDisplayText;

  EVesStatusOutcome (final boolean bSuccess, @NonNull final EVesStatusText eDisplayText)
  {
    m_bSuccess = bSuccess;
    m_eDisplayText = eDisplayText;
  }

  /**
   * @return <code>true</code> if the operation was executed, also if it changed nothing
   */
  public boolean isSuccess ()
  {
    return m_bSuccess;
  }

  /**
   * @return The English display text.
   */
  @NonNull
  @Nonempty
  public String getDisplayText ()
  {
    return getDisplayText (CApp.DEFAULT_LOCALE);
  }

  /**
   * @param aDisplayLocale
   *        The locale to resolve the text in. May not be <code>null</code>.
   * @return The display text in the locale. Never <code>null</code>.
   */
  @NonNull
  @Nonempty
  public String getDisplayText (@NonNull final Locale aDisplayLocale)
  {
    return m_eDisplayText.getDisplayText (aDisplayLocale);
  }
}
