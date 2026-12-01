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
 * The overall outcome of the commit of a wizard. There is no transaction: if the resource was
 * written and the VES not, the state is {@link #PARTIAL}; running the wizard again with the same
 * input completes it, because an identical existing artefact counts as done.
 *
 * @author Philip Helger
 */
public enum EWizardOutcome
{
  /** Everything is in the repository now (written or already present) */
  COMPLETED (EWizardStateText.OUTCOME_COMPLETED, true),
  /** The checks failed, nothing was written */
  REFUSED (EWizardStateText.OUTCOME_REFUSED, false),
  /** Something was written, but not everything. Run the wizard again with the same input. */
  PARTIAL (EWizardStateText.OUTCOME_PARTIAL, false),
  /** The first write failed, nothing was written */
  FAILED (EWizardStateText.OUTCOME_FAILED, false);

  private final IHasDisplayTextWithArgs m_aDisplayText;
  private final boolean m_bSuccess;

  EWizardOutcome (@NonNull final IHasDisplayTextWithArgs aDisplayText, final boolean bSuccess)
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
