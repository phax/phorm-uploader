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
import com.helger.phorm.uploader.text.EUploadText;
import com.helger.phorm.uploader.text.LocalizedMessage;

/**
 * The outcome of an upload or of a check without upload.
 *
 * @author Philip Helger
 */
public enum EUploadOutcome
{
  /** The artefact was written to the repository */
  UPLOADED (true, EUploadText.OUTCOME_UPLOADED),
  /** Check only: all checks passed and the artefact would be written */
  WOULD_UPLOAD (true, EUploadText.OUTCOME_WOULD_UPLOAD),
  /** The artefact exists and may not be overwritten (WORM) */
  REFUSED_WORM (false, EUploadText.OUTCOME_REFUSED_WORM),
  /** The SHA-256 hash of the file is not the expected one */
  HASH_MISMATCH (false, EUploadText.OUTCOME_HASH_MISMATCH),
  /** The coordinate, the file name or the content is not valid */
  INVALID (false, EUploadText.OUTCOME_INVALID),
  /** The repository does not exist, could not be opened or cannot be written */
  NOT_WRITABLE (false, EUploadText.OUTCOME_NOT_WRITABLE),
  /** The file is larger than the configured maximum */
  TOO_LARGE (false, EUploadText.OUTCOME_TOO_LARGE),
  /** The write lock of the repository could not be acquired in time */
  BUSY (false, EUploadText.OUTCOME_BUSY),
  /** A technical error occurred */
  ERROR (false, EUploadText.OUTCOME_ERROR);

  private final boolean m_bSuccess;
  private final EUploadText m_eDisplayText;

  EUploadOutcome (final boolean bSuccess, @NonNull final EUploadText eDisplayText)
  {
    m_bSuccess = bSuccess;
    m_eDisplayText = eDisplayText;
  }

  /**
   * @return <code>true</code> if the artefact was uploaded or would be uploaded
   */
  public boolean isSuccess ()
  {
    return m_bSuccess;
  }

  /**
   * @return The display text as a message that is resolved when it is shown. Never
   *         <code>null</code>.
   */
  @NonNull
  public LocalizedMessage getDisplayMessage ()
  {
    return LocalizedMessage.of (m_eDisplayText);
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
