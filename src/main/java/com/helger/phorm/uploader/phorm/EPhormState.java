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

import org.jspecify.annotations.NonNull;

import com.helger.annotation.Nonempty;

/**
 * The state of the connection to phorm.
 *
 * @author Philip Helger
 */
public enum EPhormState
{
  /** No phorm URL is configured - the integration is off */
  NOT_CONFIGURED ("Not configured", false),
  /** phorm cannot be reached */
  UNREACHABLE ("Not reachable", false),
  /** phorm is running but still loading its rules (it loads them in the background after the start) */
  STARTING ("Starting - rules are still loading", false),
  /** phorm is running and ready to serve validation requests */
  READY ("Ready", true),
  /** phorm answered in an unexpected way */
  ERROR ("Error", false);

  private final String m_sDisplayText;
  private final boolean m_bReady;

  EPhormState (@NonNull @Nonempty final String sDisplayText, final boolean bReady)
  {
    m_sDisplayText = sDisplayText;
    m_bReady = bReady;
  }

  @NonNull
  @Nonempty
  public String getDisplayText ()
  {
    return m_sDisplayText;
  }

  /**
   * @return <code>true</code> only for {@link #READY}
   */
  public boolean isReady ()
  {
    return m_bReady;
  }
}
