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
import com.helger.annotation.concurrent.Immutable;
import com.helger.base.enforce.ValueEnforcer;

/**
 * One artefact that the wizard writes: the resource or the VES.
 *
 * @author Philip Helger
 */
@Immutable
public final class XsdWizardPlanItem
{
  private final boolean m_bVES;
  private final String m_sCoordinate;
  private final String m_sFileExt;
  private final long m_nSize;
  private final String m_sSha256;
  private final EWizardItemState m_eState;

  XsdWizardPlanItem (final boolean bVES,
                     @NonNull @Nonempty final String sCoordinate,
                     @NonNull @Nonempty final String sFileExt,
                     final long nSize,
                     @NonNull @Nonempty final String sSha256,
                     @NonNull final EWizardItemState eState)
  {
    ValueEnforcer.notEmpty (sCoordinate, "Coordinate");
    ValueEnforcer.notEmpty (sFileExt, "FileExt");
    ValueEnforcer.notEmpty (sSha256, "Sha256");
    ValueEnforcer.notNull (eState, "State");
    m_bVES = bVES;
    m_sCoordinate = sCoordinate;
    m_sFileExt = sFileExt;
    m_nSize = nSize;
    m_sSha256 = sSha256;
    m_eState = eState;
  }

  /**
   * @return <code>true</code> for the VES, <code>false</code> for the resource.
   */
  public boolean isVES ()
  {
    return m_bVES;
  }

  @NonNull
  @Nonempty
  public String getCoordinate ()
  {
    return m_sCoordinate;
  }

  @NonNull
  @Nonempty
  public String getFileExt ()
  {
    return m_sFileExt;
  }

  public long getSize ()
  {
    return m_nSize;
  }

  @NonNull
  @Nonempty
  public String getSha256 ()
  {
    return m_sSha256;
  }

  @NonNull
  public EWizardItemState getState ()
  {
    return m_eState;
  }
}
