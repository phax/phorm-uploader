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

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.concurrent.Immutable;
import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.phorm.client.PhormRepository;

/**
 * The state of the connected phorm instance at one point in time.
 *
 * @author Philip Helger
 */
@Immutable
public final class PhormStatus
{
  private final EPhormState m_eState;
  private final String m_sMessage;
  private final String m_sServerVersion;
  private final int m_nVESIDCount;
  private final ICommonsList <PhormRepository> m_aRepositories;
  private final String m_sRepositoriesMessage;
  private final OffsetDateTime m_aCheckedAt;

  public PhormStatus (@NonNull final EPhormState eState,
                      @NonNull final String sMessage,
                      @Nullable final String sServerVersion,
                      final int nVESIDCount,
                      @Nullable final Iterable <PhormRepository> aRepositories,
                      @Nullable final String sRepositoriesMessage)
  {
    ValueEnforcer.notNull (eState, "State");
    ValueEnforcer.notNull (sMessage, "Message");
    m_eState = eState;
    m_sMessage = sMessage;
    m_sServerVersion = sServerVersion;
    m_nVESIDCount = nVESIDCount;
    m_aRepositories = aRepositories == null ? null : new CommonsArrayList <> (aRepositories);
    m_sRepositoriesMessage = sRepositoriesMessage;
    m_aCheckedAt = OffsetDateTime.now ();
  }

  @NonNull
  public EPhormState getState ()
  {
    return m_eState;
  }

  /**
   * @return A message that is safe to show, never <code>null</code>.
   */
  @NonNull
  public String getMessage ()
  {
    return m_sMessage;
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
   * @return The reason why the repositories are not contained or <code>null</code>.
   */
  @Nullable
  public String getRepositoriesMessage ()
  {
    return m_sRepositoriesMessage;
  }

  @NonNull
  public OffsetDateTime getCheckedAt ()
  {
    return m_aCheckedAt;
  }
}
