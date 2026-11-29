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
 * The state of one artefact that a wizard writes, compared to the content of the repository.
 *
 * @author Philip Helger
 */
public enum EWizardItemState
{
  /** The artefact does not exist and will be created */
  NEW ("New", true),
  /** The artefact exists with identical content (same SHA-256), nothing is written */
  IDENTICAL ("Already present with identical content", true),
  /** The artefact exists, has a SNAPSHOT version and is overwritten */
  OVERWRITE ("Existing SNAPSHOT artefact is overwritten", true),
  /** The artefact exists with different content and cannot be overwritten (WORM) */
  CONFLICT ("Exists with different content - cannot be overwritten", false);

  private final String m_sDisplayText;
  private final boolean m_bAcceptable;

  EWizardItemState (@NonNull @Nonempty final String sDisplayText, final boolean bAcceptable)
  {
    m_sDisplayText = sDisplayText;
    m_bAcceptable = bAcceptable;
  }

  @NonNull
  @Nonempty
  public String getDisplayText ()
  {
    return m_sDisplayText;
  }

  /**
   * @return <code>true</code> if this state does not prevent the commit
   */
  public boolean isAcceptable ()
  {
    return m_bAcceptable;
  }
}
