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

import java.util.Locale;

import org.jspecify.annotations.NonNull;

import com.helger.annotation.Nonempty;
import com.helger.phorm.uploader.config.CApp;
import com.helger.phorm.uploader.text.EPhormText;

/**
 * The state of the connection to phorm.
 *
 * @author Philip Helger
 */
public enum EPhormState
{
  /** No phorm URL is configured - the integration is off */
  NOT_CONFIGURED (EPhormText.STATE_NOT_CONFIGURED, false),
  /** phorm cannot be reached */
  UNREACHABLE (EPhormText.STATE_UNREACHABLE, false),
  /**
   * phorm is running but still loading its rules (it loads them in the background after the start)
   */
  STARTING (EPhormText.STATE_STARTING, false),
  /** phorm is running and ready to serve validation requests */
  READY (EPhormText.STATE_READY, true),
  /** phorm answered in an unexpected way */
  ERROR (EPhormText.STATE_ERROR, false);

  private final EPhormText m_eDisplayText;
  private final boolean m_bReady;

  EPhormState (@NonNull final EPhormText eDisplayText, final boolean bReady)
  {
    m_eDisplayText = eDisplayText;
    m_bReady = bReady;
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

  /**
   * @return <code>true</code> only for {@link #READY}
   */
  public boolean isReady ()
  {
    return m_bReady;
  }
}
