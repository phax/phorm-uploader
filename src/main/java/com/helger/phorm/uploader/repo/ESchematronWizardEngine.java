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
import com.helger.schematron.ESchematronEngine;

/**
 * The Schematron engines that the wizard "Publish Schematron / XSLT" offers, for the engine of the
 * VES (mode "as is") and for the transpilation (mode "transpile"). The IDs are those of
 * {@link ESchematronEngine}. The other engines of that enum (pure, pure-xslt, xslt) are not
 * offered.
 *
 * @author Philip Helger
 */
public enum ESchematronWizardEngine
{
  ISO (ESchematronEngine.ISO_SCHEMATRON, "ISO Schematron"),
  SCHXSLT (ESchematronEngine.SCHXSLT1, "SchXslt"),
  SCHXSLT2 (ESchematronEngine.SCHXSLT2, "SchXslt2");

  /** The default engine */
  public static final ESchematronWizardEngine DEFAULT = SCHXSLT2;

  private final ESchematronEngine m_eEngine;
  private final String m_sDisplayText;

  ESchematronWizardEngine (@NonNull final ESchematronEngine eEngine, @NonNull @Nonempty final String sDisplayText)
  {
    m_eEngine = eEngine;
    m_sDisplayText = sDisplayText;
  }

  @NonNull
  public ESchematronEngine getEngine ()
  {
    return m_eEngine;
  }

  /**
   * @return The ID as used in the VES (<code>iso-schematron</code>, <code>schxslt</code> or
   *         <code>schxslt2</code>).
   */
  @NonNull
  @Nonempty
  public String getID ()
  {
    return m_eEngine.getID ();
  }

  @NonNull
  @Nonempty
  public String getDisplayText ()
  {
    return m_sDisplayText;
  }

  @Nullable
  public static ESchematronWizardEngine getFromIDOrNull (@Nullable final String sID)
  {
    for (final ESchematronWizardEngine e : values ())
      if (e.getID ().equals (sID))
        return e;
    return null;
  }
}
