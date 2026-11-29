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
 * The overall outcome of the commit of a wizard. There is no transaction: if the resource was
 * written and the VES not, the state is {@link #PARTIAL}; running the wizard again with the same
 * input completes it, because an identical existing artefact counts as done.
 *
 * @author Philip Helger
 */
public enum EWizardOutcome
{
  /** Everything is in the repository now (written or already present) */
  COMPLETED ("Completed", true),
  /** The checks failed, nothing was written */
  REFUSED ("Refused - nothing was written", false),
  /** Something was written, but not everything. Run the wizard again with the same input. */
  PARTIAL ("Partially written - run the wizard again with the same input", false),
  /** The first write failed, nothing was written */
  FAILED ("Failed - nothing was written", false);

  private final String m_sDisplayText;
  private final boolean m_bSuccess;

  EWizardOutcome (@NonNull @Nonempty final String sDisplayText, final boolean bSuccess)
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
