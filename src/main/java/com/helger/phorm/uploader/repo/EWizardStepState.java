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

import com.helger.annotation.Nonempty;

/**
 * The state of one step of the commit of a wizard.
 *
 * @author Philip Helger
 */
public enum EWizardStepState
{
  /** The artefact was written */
  DONE ("Written", true),
  /** The artefact was already present with identical content - nothing to do */
  ALREADY_PRESENT ("Already present, identical", true),
  /** The artefact could not be written */
  FAILED ("Failed", false),
  /** Not tried, because a previous step failed */
  SKIPPED ("Skipped", false);

  private final String m_sDisplayText;
  private final boolean m_bSuccess;

  EWizardStepState (@NonNull @Nonempty final String sDisplayText, final boolean bSuccess)
  {
    m_sDisplayText = sDisplayText;
    m_bSuccess = bSuccess;
  }

  @NonNull
  @Nonempty
  public String getDisplayText ()
  {
    return m_sDisplayText;
  }

  public boolean isSuccess ()
  {
    return m_bSuccess;
  }
}
