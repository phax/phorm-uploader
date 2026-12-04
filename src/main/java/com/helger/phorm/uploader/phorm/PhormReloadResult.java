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
package com.helger.phorm.uploader.phorm;

import java.time.OffsetDateTime;
import java.util.Locale;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.Nonnegative;
import com.helger.annotation.concurrent.Immutable;
import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.phorm.uploader.text.LocalizedMessage;

/**
 * The result of reloading the repositories of phorm.
 *
 * @author Philip Helger
 */
@Immutable
public final class PhormReloadResult
{
  private final boolean m_bSuccess;
  private final LocalizedMessage m_aMessage;
  private final ICommonsList <String> m_aAdded;
  private final ICommonsList <String> m_aRemoved;
  private final ICommonsList <String> m_aErrors;
  private final OffsetDateTime m_aTime;
  private final String m_sUserID;

  public PhormReloadResult (final boolean bSuccess,
                            @NonNull final LocalizedMessage aMessage,
                            @NonNull final Iterable <String> aAdded,
                            @NonNull final Iterable <String> aRemoved,
                            @NonNull final Iterable <String> aErrors,
                            @Nullable final String sUserID)
  {
    ValueEnforcer.notNull (aMessage, "Message");
    ValueEnforcer.notNull (aAdded, "Added");
    ValueEnforcer.notNull (aRemoved, "Removed");
    ValueEnforcer.notNull (aErrors, "Errors");
    m_bSuccess = bSuccess;
    m_aMessage = aMessage;
    m_aAdded = new CommonsArrayList <> (aAdded);
    m_aRemoved = new CommonsArrayList <> (aRemoved);
    m_aErrors = new CommonsArrayList <> (aErrors);
    m_aTime = OffsetDateTime.now ();
    m_sUserID = sUserID;
  }

  /**
   * @return <code>true</code> if phorm swapped to the newly loaded rules
   */
  public boolean isSuccess ()
  {
    return m_bSuccess;
  }

  /**
   * @return A message in English that is safe to show, as used in the log and the audit trail.
   *         Never <code>null</code>.
   */
  @NonNull
  public String getMessage ()
  {
    return m_aMessage.getEnglish ();
  }

  /**
   * @param aDisplayLocale
   *        The locale to resolve the message in. May not be <code>null</code>.
   * @return A message in the locale that is safe to show, never <code>null</code>.
   */
  @NonNull
  public String getMessage (@NonNull final Locale aDisplayLocale)
  {
    return m_aMessage.getText (aDisplayLocale);
  }

  /**
   * @return The VESIDs that are new after the reload.
   */
  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <String> getAllAdded ()
  {
    return m_aAdded.getClone ();
  }

  @Nonnegative
  public int getAddedCount ()
  {
    return m_aAdded.size ();
  }

  /**
   * @return The VESIDs that are gone after the reload.
   */
  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <String> getAllRemoved ()
  {
    return m_aRemoved.getClone ();
  }

  @Nonnegative
  public int getRemovedCount ()
  {
    return m_aRemoved.size ();
  }

  /**
   * @return The error texts reported by phorm.
   */
  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <String> getAllErrors ()
  {
    return m_aErrors.getClone ();
  }

  @Nonnegative
  public int getErrorCount ()
  {
    return m_aErrors.size ();
  }

  @NonNull
  public OffsetDateTime getTime ()
  {
    return m_aTime;
  }

  /**
   * @return The ID of the user that triggered the reload or <code>null</code>.
   */
  @Nullable
  public String getUserID ()
  {
    return m_sUserID;
  }
}
