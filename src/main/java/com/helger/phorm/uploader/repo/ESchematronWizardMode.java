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
import org.jspecify.annotations.Nullable;

import com.helger.annotation.Nonempty;

/**
 * What the wizard "Publish Schematron / XSLT" does with the uploaded file.
 *
 * @author Philip Helger
 */
public enum ESchematronWizardMode
{
  /** The Schematron is uploaded as it is (a ZIP: resolved); phorm transpiles it when loading */
  AS_IS ("as-is", "Schematron as is (phorm transpiles it when it loads the VES)", "sch", ".sch"),
  /** The Schematron is converted to an XSLT before the upload; only the XSLT is uploaded */
  TRANSPILE ("transpile", "Transpile to XSLT before the upload (only the XSLT is uploaded)", "xslt", ".xslt"),
  /** A hand-written XSLT is uploaded as it is */
  XSLT ("xslt", "XSLT as is (a single file)", "xslt", ".xslt");

  private final String m_sID;
  private final String m_sDisplayText;
  private final String m_sResourceType;
  private final String m_sResourceFileExt;

  ESchematronWizardMode (@NonNull @Nonempty final String sID,
                         @NonNull @Nonempty final String sDisplayText,
                         @NonNull @Nonempty final String sResourceType,
                         @NonNull @Nonempty final String sResourceFileExt)
  {
    m_sID = sID;
    m_sDisplayText = sDisplayText;
    m_sResourceType = sResourceType;
    m_sResourceFileExt = sResourceFileExt;
  }

  @NonNull
  @Nonempty
  public String getID ()
  {
    return m_sID;
  }

  @NonNull
  @Nonempty
  public String getDisplayText ()
  {
    return m_sDisplayText;
  }

  /**
   * @return The resource type of the VES: <code>sch</code> or <code>xslt</code>.
   */
  @NonNull
  @Nonempty
  public String getResourceType ()
  {
    return m_sResourceType;
  }

  /**
   * @return The file extension of the resource in the repository, including the dot.
   */
  @NonNull
  @Nonempty
  public String getResourceFileExt ()
  {
    return m_sResourceFileExt;
  }

  /**
   * @return <code>true</code> if the input is a Schematron (a <code>.sch</code> or a ZIP), and not
   *         an XSLT.
   */
  public boolean isSchematronInput ()
  {
    return this != XSLT;
  }

  @Nullable
  public static ESchematronWizardMode getFromIDOrNull (@Nullable final String sID)
  {
    for (final ESchematronWizardMode e : values ())
      if (e.m_sID.equals (sID))
        return e;
    return null;
  }
}
