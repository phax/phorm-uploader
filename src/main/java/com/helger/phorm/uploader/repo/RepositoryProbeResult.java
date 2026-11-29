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

import java.time.LocalDateTime;
import java.util.Locale;

import org.jspecify.annotations.NonNull;

import com.helger.annotation.Nonempty;
import com.helger.annotation.concurrent.Immutable;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.phorm.uploader.text.LocalizedMessage;

/**
 * The result of actively probing a repository. The message contains no secrets.
 *
 * @author Philip Helger
 */
@Immutable
public final class RepositoryProbeResult
{
  private final ERepositoryAccess m_eReadable;
  private final LocalizedMessage m_aMessage;
  private final LocalDateTime m_aProbeDT;

  RepositoryProbeResult (@NonNull final ERepositoryAccess eReadable, @NonNull final LocalizedMessage aMessage)
  {
    ValueEnforcer.notNull (eReadable, "Readable");
    ValueEnforcer.notNull (aMessage, "Message");
    m_eReadable = eReadable;
    m_aMessage = aMessage;
    m_aProbeDT = LocalDateTime.now ();
  }

  /**
   * @return {@link ERepositoryAccess#YES} if the repository was read successfully,
   *         {@link ERepositoryAccess#NO} if it could not be read and {@link ERepositoryAccess#UNKNOWN}
   *         if the probe is not possible for this repository.
   */
  @NonNull
  public ERepositoryAccess getReadable ()
  {
    return m_eReadable;
  }

  /**
   * @return The message in English. Never <code>null</code>.
   */
  @NonNull
  @Nonempty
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
  @Nonempty
  public String getMessage (@NonNull final Locale aDisplayLocale)
  {
    return m_aMessage.getText (aDisplayLocale);
  }

  @NonNull
  public LocalDateTime getProbeDateTime ()
  {
    return m_aProbeDT;
  }
}
