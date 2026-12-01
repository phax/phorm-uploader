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
 * The operations that change the status (the <code>.status</code> file) of a VES. They correspond
 * to the ph-scuba CLI commands <code>ves add-status</code>, <code>ves deprecate</code>,
 * <code>ves undeprecate</code> and <code>ves validity</code>.
 *
 * @author Philip Helger
 */
public enum EVesStatusOperation
{
  /** Upload a new status file (<code>ves add-status</code>) */
  ADD_STATUS ("add-status", EVesStatusText.OP_ADD_STATUS),
  /** Mark a VES as deprecated (<code>ves deprecate</code>) */
  DEPRECATE ("deprecate", EVesStatusText.OP_DEPRECATE),
  /** Revert the deprecation of a VES (<code>ves undeprecate</code>) */
  REVERT_DEPRECATION ("undeprecate", EVesStatusText.OP_REVERT_DEPRECATION),
  /** Set the validity dates of a VES (<code>ves validity</code>) */
  VALIDITY ("validity", EVesStatusText.OP_VALIDITY);

  private final String m_sID;
  private final EVesStatusText m_eDisplayText;

  EVesStatusOperation (@NonNull @Nonempty final String sID, @NonNull final EVesStatusText eDisplayText)
  {
    m_sID = sID;
    m_eDisplayText = eDisplayText;
  }

  /**
   * @return The ID of the operation, as used in the audit. It is the name of the CLI command.
   */
  @NonNull
  @Nonempty
  public String getID ()
  {
    return m_sID;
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
