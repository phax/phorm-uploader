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
import com.helger.base.enforce.ValueEnforcer;
import com.helger.phorm.uploader.config.CApp;
import com.helger.phorm.uploader.text.EWizardStateText;
import com.helger.text.display.IHasDisplayTextWithArgs;

/**
 * The state of one step of the commit of a wizard.
 *
 * @author Philip Helger
 */
public enum EWizardStepState
{
  /** The artefact was written */
  DONE (EWizardStateText.STEP_DONE, true),
  /** The artefact was already present with identical content - nothing to do */
  ALREADY_PRESENT (EWizardStateText.STEP_ALREADY_PRESENT, true),
  /** The artefact could not be written */
  FAILED (EWizardStateText.STEP_FAILED, false),
  /** Not tried, because a previous step failed */
  SKIPPED (EWizardStateText.STEP_SKIPPED, false);

  private final IHasDisplayTextWithArgs m_aDisplayText;
  private final boolean m_bSuccess;

  EWizardStepState (@NonNull final IHasDisplayTextWithArgs aDisplayText, final boolean bSuccess)
  {
    m_aDisplayText = aDisplayText;
    m_bSuccess = bSuccess;
  }

  /**
   * @return The English display text, as used in the log and the audit trail.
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
   * @return The display text in the locale, the English text if there is none in that locale.
   */
  @NonNull
  @Nonempty
  public String getDisplayText (@NonNull final Locale aDisplayLocale)
  {
    ValueEnforcer.notNull (aDisplayLocale, "DisplayLocale");
    final String ret = m_aDisplayText.getDisplayText (aDisplayLocale);
    return ret != null ? ret : m_aDisplayText.getDisplayText (CApp.DEFAULT_LOCALE);
  }

  public boolean isSuccess ()
  {
    return m_bSuccess;
  }
}
