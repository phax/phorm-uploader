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

import org.jspecify.annotations.NonNull;

import com.helger.annotation.concurrent.Immutable;
import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;

/**
 * The result of the commit of the wizard "Publish XSD".
 *
 * @author Philip Helger
 */
@Immutable
public final class XsdWizardResult
{
  private final EWizardOutcome m_eOutcome;
  private final String m_sMessage;
  private final XsdWizardPlan m_aPlan;
  private final ICommonsList <XsdWizardStepResult> m_aSteps;

  XsdWizardResult (@NonNull final EWizardOutcome eOutcome,
                   @NonNull final String sMessage,
                   @NonNull final XsdWizardPlan aPlan,
                   @NonNull final ICommonsList <XsdWizardStepResult> aSteps)
  {
    ValueEnforcer.notNull (eOutcome, "Outcome");
    ValueEnforcer.notNull (sMessage, "Message");
    ValueEnforcer.notNull (aPlan, "Plan");
    ValueEnforcer.notNull (aSteps, "Steps");
    m_eOutcome = eOutcome;
    m_sMessage = sMessage;
    m_aPlan = aPlan;
    m_aSteps = new CommonsArrayList <> (aSteps);
  }

  @NonNull
  public EWizardOutcome getOutcome ()
  {
    return m_eOutcome;
  }

  @NonNull
  public String getMessage ()
  {
    return m_sMessage;
  }

  /**
   * @return The plan that was checked inside the commit, under the write lock of the repository.
   */
  @NonNull
  public XsdWizardPlan getPlan ()
  {
    return m_aPlan;
  }

  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <XsdWizardStepResult> getAllSteps ()
  {
    return m_aSteps.getClone ();
  }
}
