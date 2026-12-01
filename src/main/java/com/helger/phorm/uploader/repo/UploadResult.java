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
import org.jspecify.annotations.Nullable;

import com.helger.annotation.concurrent.Immutable;
import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.phorm.uploader.text.LocalizedMessage;

/**
 * The result of an upload or of a check without upload. The texts contain no secrets and no file
 * content.
 *
 * @author Philip Helger
 */
@Immutable
public final class UploadResult
{
  private final EUploadOutcome m_eOutcome;
  private final LocalizedMessage m_aMessage;
  private final String m_sRepositoryID;
  private final String m_sCoordinate;
  private final String m_sFileExt;
  private final String m_sSha256;
  private final long m_nSize;
  private final boolean m_bOverwrite;
  private final ICommonsList <String> m_aDetails;

  UploadResult (@NonNull final EUploadOutcome eOutcome,
                @NonNull final LocalizedMessage aMessage,
                @Nullable final String sRepositoryID,
                @Nullable final String sCoordinate,
                @Nullable final String sFileExt,
                @Nullable final String sSha256,
                final long nSize,
                final boolean bOverwrite,
                @NonNull final ICommonsList <String> aDetails)
  {
    ValueEnforcer.notNull (eOutcome, "Outcome");
    ValueEnforcer.notNull (aMessage, "Message");
    ValueEnforcer.notNull (aDetails, "Details");
    m_eOutcome = eOutcome;
    m_aMessage = aMessage;
    m_sRepositoryID = sRepositoryID;
    m_sCoordinate = sCoordinate;
    m_sFileExt = sFileExt;
    m_sSha256 = sSha256;
    m_nSize = nSize;
    m_bOverwrite = bOverwrite;
    m_aDetails = new CommonsArrayList <> (aDetails);
  }

  @NonNull
  public EUploadOutcome getOutcome ()
  {
    return m_eOutcome;
  }

  public boolean isSuccess ()
  {
    return m_eOutcome.isSuccess ();
  }

  /**
   * @return The explanation of the outcome as a message that is resolved when it is shown. Never
   *         <code>null</code>.
   */
  @NonNull
  public LocalizedMessage getMessageObject ()
  {
    return m_aMessage;
  }

  /**
   * @return A human readable explanation of the outcome in English, as used in the log. Never
   *         <code>null</code>.
   */
  @NonNull
  public String getMessage ()
  {
    return m_aMessage.getEnglish ();
  }

  /**
   * @param aDisplayLocale
   *        The locale to resolve the message in. May not be <code>null</code>.
   * @return A human readable explanation of the outcome in the locale. Never <code>null</code>.
   */
  @NonNull
  public String getMessage (@NonNull final Locale aDisplayLocale)
  {
    return m_aMessage.getText (aDisplayLocale);
  }

  @Nullable
  public String getRepositoryID ()
  {
    return m_sRepositoryID;
  }

  /**
   * @return The normalized coordinate (<code>groupID:artifactID:version[:classifier]</code>) or
   *         <code>null</code> if it could not be parsed.
   */
  @Nullable
  public String getCoordinate ()
  {
    return m_sCoordinate;
  }

  /**
   * @return The file extension including the leading dot or <code>null</code> if the file has none.
   */
  @Nullable
  public String getFileExt ()
  {
    return m_sFileExt;
  }

  /**
   * @return The lower case hex encoded SHA-256 hash value of the content or <code>null</code> if
   *         the content was not read.
   */
  @Nullable
  public String getSha256 ()
  {
    return m_sSha256;
  }

  public long getSize ()
  {
    return m_nSize;
  }

  /**
   * @return <code>true</code> if an existing SNAPSHOT artefact was (or would be) replaced.
   */
  public boolean isOverwrite ()
  {
    return m_bOverwrite;
  }

  /**
   * @return Additional texts, like the findings of the content check. Never <code>null</code>.
   */
  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <String> getAllDetails ()
  {
    return m_aDetails.getClone ();
  }
}
