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
import org.jspecify.annotations.Nullable;

import com.helger.annotation.concurrent.Immutable;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.phorm.uploader.text.LocalizedMessage;

/**
 * The result of one step (resource or VES) of the commit of a wizard.
 *
 * @author Philip Helger
 */
@Immutable
public final class WizardStepResult
{
  private final WizardPlanItem m_aItem;
  private final EWizardStepState m_eState;
  private final LocalizedMessage m_aMessage;

  WizardStepResult (@NonNull final WizardPlanItem aItem,
                       @NonNull final EWizardStepState eState,
                       @Nullable final LocalizedMessage aMessage)
  {
    ValueEnforcer.notNull (aItem, "Item");
    ValueEnforcer.notNull (eState, "State");
    m_aItem = aItem;
    m_eState = eState;
    m_aMessage = aMessage;
  }

  @NonNull
  public WizardPlanItem getItem ()
  {
    return m_aItem;
  }

  @NonNull
  public EWizardStepState getState ()
  {
    return m_eState;
  }

  /**
   * @return The message in English, as used in the log. <code>null</code> if there is none.
   */
  @Nullable
  public String getMessage ()
  {
    return m_aMessage == null ? null : m_aMessage.getEnglish ();
  }

  /**
   * @param aDisplayLocale
   *        The locale to resolve the message in. May not be <code>null</code>.
   * @return The message in the locale. <code>null</code> if there is none.
   */
  @Nullable
  public String getMessage (@NonNull final Locale aDisplayLocale)
  {
    return m_aMessage == null ? null : m_aMessage.getText (aDisplayLocale);
  }
}
