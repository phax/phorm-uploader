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
 * The state of one artefact that a wizard writes, compared to the content of the repository.
 *
 * @author Philip Helger
 */
public enum EWizardItemState
{
  /** The artefact does not exist and will be created */
  NEW (EWizardStateText.ITEM_NEW, true),
  /** The artefact exists with identical content (same SHA-256), nothing is written */
  IDENTICAL (EWizardStateText.ITEM_IDENTICAL, true),
  /** The artefact exists, has a SNAPSHOT version and is overwritten */
  OVERWRITE (EWizardStateText.ITEM_OVERWRITE, true),
  /** The artefact exists with different content and cannot be overwritten (WORM) */
  CONFLICT (EWizardStateText.ITEM_CONFLICT, false);

  private final IHasDisplayTextWithArgs m_aDisplayText;
  private final boolean m_bAcceptable;

  EWizardItemState (@NonNull final IHasDisplayTextWithArgs aDisplayText, final boolean bAcceptable)
  {
    m_aDisplayText = aDisplayText;
    m_bAcceptable = bAcceptable;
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

  /**
   * @return <code>true</code> if this state does not prevent the commit
   */
  public boolean isAcceptable ()
  {
    return m_bAcceptable;
  }
}
