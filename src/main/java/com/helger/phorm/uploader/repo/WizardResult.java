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

import com.helger.annotation.concurrent.Immutable;
import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.phorm.uploader.text.LocalizedMessage;

/**
 * The result of the commit of a publishing wizard.
 *
 * @author Philip Helger
 */
@Immutable
public final class WizardResult
{
  private final EWizardOutcome m_eOutcome;
  private final LocalizedMessage m_aMessage;
  private final WizardPlan m_aPlan;
  private final ICommonsList <WizardStepResult> m_aSteps;

  WizardResult (@NonNull final EWizardOutcome eOutcome,
                   @NonNull final LocalizedMessage aMessage,
                   @NonNull final WizardPlan aPlan,
                   @NonNull final ICommonsList <WizardStepResult> aSteps)
  {
    ValueEnforcer.notNull (eOutcome, "Outcome");
    ValueEnforcer.notNull (aMessage, "Message");
    ValueEnforcer.notNull (aPlan, "Plan");
    ValueEnforcer.notNull (aSteps, "Steps");
    m_eOutcome = eOutcome;
    m_aMessage = aMessage;
    m_aPlan = aPlan;
    m_aSteps = new CommonsArrayList <> (aSteps);
  }

  @NonNull
  public EWizardOutcome getOutcome ()
  {
    return m_eOutcome;
  }

  /**
   * @return The message in English, as used in the log and the audit trail. Never
   *         <code>null</code>.
   */
  @NonNull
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
  public String getMessage (@NonNull final Locale aDisplayLocale)
  {
    return m_aMessage.getText (aDisplayLocale);
  }

  /**
   * @return The plan that was checked inside the commit, under the write lock of the repository.
   */
  @NonNull
  public WizardPlan getPlan ()
  {
    return m_aPlan;
  }

  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <WizardStepResult> getAllSteps ()
  {
    return m_aSteps.getClone ();
  }
}
