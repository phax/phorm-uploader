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

import com.helger.annotation.concurrent.Immutable;
import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.phorm.client.PhormRepository;
import com.helger.phorm.uploader.text.LocalizedMessage;

/**
 * The state of the connected phorm instance at one point in time.
 *
 * @author Philip Helger
 */
@Immutable
public final class PhormStatus
{
  private final EPhormState m_eState;
  private final LocalizedMessage m_aMessage;
  private final String m_sServerVersion;
  private final int m_nVESIDCount;
  private final ICommonsList <PhormRepository> m_aRepositories;
  private final LocalizedMessage m_aRepositoriesMessage;
  private final OffsetDateTime m_aCheckedAt;

  public PhormStatus (@NonNull final EPhormState eState,
                      @NonNull final LocalizedMessage aMessage,
                      @Nullable final String sServerVersion,
                      final int nVESIDCount,
                      @Nullable final Iterable <PhormRepository> aRepositories,
                      @Nullable final LocalizedMessage aRepositoriesMessage)
  {
    ValueEnforcer.notNull (eState, "State");
    ValueEnforcer.notNull (aMessage, "Message");
    m_eState = eState;
    m_aMessage = aMessage;
    m_sServerVersion = sServerVersion;
    m_nVESIDCount = nVESIDCount;
    m_aRepositories = aRepositories == null ? null : new CommonsArrayList <> (aRepositories);
    m_aRepositoriesMessage = aRepositoriesMessage;
    m_aCheckedAt = OffsetDateTime.now ();
  }

  @NonNull
  public EPhormState getState ()
  {
    return m_eState;
  }

  /**
   * @return A message in English that is safe to show. Never <code>null</code>.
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
   * @return The version of phorm as text or <code>null</code> if unknown.
   */
  @Nullable
  public String getServerVersion ()
  {
    return m_sServerVersion;
  }

  /**
   * @return The number of VESIDs (including deprecated ones) or -1 if unknown.
   */
  public int getVESIDCount ()
  {
    return m_nVESIDCount;
  }

  /**
   * @return <code>true</code> if the repositories as phorm sees them are contained.
   */
  public boolean hasRepositories ()
  {
    return m_aRepositories != null;
  }

  /**
   * @return The repositories as phorm sees them. Empty if not available.
   */
  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <PhormRepository> getAllRepositories ()
  {
    return m_aRepositories == null ? new CommonsArrayList <> () : m_aRepositories.getClone ();
  }

  /**
   * @return The reason why the repositories are not contained, in English, or <code>null</code>.
   */
  @Nullable
  public String getRepositoriesMessage ()
  {
    return m_aRepositoriesMessage == null ? null : m_aRepositoriesMessage.getEnglish ();
  }

  /**
   * @param aDisplayLocale
   *        The locale to resolve the message in. May not be <code>null</code>.
   * @return The reason why the repositories are not contained, in the locale, or <code>null</code>.
   */
  @Nullable
  public String getRepositoriesMessage (@NonNull final Locale aDisplayLocale)
  {
    return m_aRepositoriesMessage == null ? null : m_aRepositoriesMessage.getText (aDisplayLocale);
  }

  @NonNull
  public OffsetDateTime getCheckedAt ()
  {
    return m_aCheckedAt;
  }
}
