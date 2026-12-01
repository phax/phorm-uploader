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
 * The result of the content check of a single file, see {@link ValidateService}.
 *
 * @author Philip Helger
 */
@Immutable
public final class ValidationResult
{
  private final String m_sFileName;
  private final String m_sFileExt;
  private final boolean m_bValid;
  private final LocalizedMessage m_aMessage;
  private final String m_sSha256;
  private final ICommonsList <String> m_aDetails;

  ValidationResult (@Nullable final String sFileName,
                    @Nullable final String sFileExt,
                    final boolean bValid,
                    @NonNull final LocalizedMessage aMessage,
                    @Nullable final String sSha256,
                    @NonNull final ICommonsList <String> aDetails)
  {
    ValueEnforcer.notNull (aMessage, "Message");
    ValueEnforcer.notNull (aDetails, "Details");
    m_sFileName = sFileName;
    m_sFileExt = sFileExt;
    m_bValid = bValid;
    m_aMessage = aMessage;
    m_sSha256 = sSha256;
    m_aDetails = new CommonsArrayList <> (aDetails);
  }

  @Nullable
  public String getFileName ()
  {
    return m_sFileName;
  }

  @Nullable
  public String getFileExt ()
  {
    return m_sFileExt;
  }

  /**
   * @return <code>true</code> only if there is a check for the file extension and the content
   *         passed it.
   */
  public boolean isValid ()
  {
    return m_bValid;
  }

  /**
   * @return The message in English, as used in the log. Never <code>null</code>.
   */
  @NonNull
  public String getMessage ()
  {
    return m_aMessage.getEnglish ();
  }

  /**
   * @param aDisplayLocale
   *        The locale to resolve the message in. May not be <code>null</code>.
   * @return The message in the locale. Never <code>null</code>.
   */
  @NonNull
  public String getMessage (@NonNull final Locale aDisplayLocale)
  {
    return m_aMessage.getText (aDisplayLocale);
  }

  /**
   * @return The lower case hex encoded SHA-256 hash value or <code>null</code> if the file was not
   *         read.
   */
  @Nullable
  public String getSha256 ()
  {
    return m_sSha256;
  }

  /**
   * @return The findings of the content check. Never <code>null</code>.
   */
  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <String> getAllDetails ()
  {
    return m_aDetails.getClone ();
  }
}
