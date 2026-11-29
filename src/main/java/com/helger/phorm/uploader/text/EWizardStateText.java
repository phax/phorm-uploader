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
package com.helger.phorm.uploader.text;

import java.util.Locale;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.misc.Translatable;
import com.helger.text.IMultilingualText;
import com.helger.text.display.IHasDisplayTextWithArgs;
import com.helger.text.resolve.DefaultTextResolver;
import com.helger.text.util.TextHelper;

/**
 * Texts of the states and outcomes of the publishing wizards and of the modes of the Schematron wizard.<br>
 * Texts with arguments use the <code>MessageFormat</code> syntax, so single quotes must be doubled
 * (<code>''</code>) in these texts only.
 *
 * @author Philip Helger
 */
@Translatable
public enum EWizardStateText implements IHasDisplayTextWithArgs
{
  OUTCOME_COMPLETED ("Abgeschlossen",
                     "Completed"),
  OUTCOME_REFUSED ("Abgelehnt - es wurde nichts geschrieben",
                   "Refused - nothing was written"),
  OUTCOME_PARTIAL ("Teilweise geschrieben - starten Sie den Assistenten erneut mit denselben Eingaben",
                   "Partially written - run the wizard again with the same input"),
  OUTCOME_FAILED ("Fehlgeschlagen - es wurde nichts geschrieben",
                  "Failed - nothing was written"),
  ITEM_NEW ("Neu",
            "New"),
  ITEM_IDENTICAL ("Bereits mit identischem Inhalt vorhanden",
                  "Already present with identical content"),
  ITEM_OVERWRITE ("Vorhandenes SNAPSHOT-Artefakt wird überschrieben",
                  "Existing SNAPSHOT artefact is overwritten"),
  ITEM_CONFLICT ("Mit anderem Inhalt vorhanden - kann nicht überschrieben werden",
                 "Exists with different content - cannot be overwritten"),
  STEP_DONE ("Geschrieben",
             "Written"),
  STEP_ALREADY_PRESENT ("Bereits vorhanden, identisch",
                        "Already present, identical"),
  STEP_FAILED ("Fehlgeschlagen",
               "Failed"),
  STEP_SKIPPED ("Übersprungen",
                "Skipped"),
  MODE_AS_IS ("Schematron unverändert (phorm transpiliert es beim Laden des VES)",
              "Schematron as is (phorm transpiles it when it loads the VES)"),
  MODE_TRANSPILE ("Vor dem Hochladen in XSLT transpilieren (nur das XSLT wird hochgeladen)",
                  "Transpile to XSLT before the upload (only the XSLT is uploaded)"),
  MODE_XSLT ("XSLT unverändert (eine einzelne Datei)",
             "XSLT as is (a single file)");

  private final IMultilingualText m_aTP;

  EWizardStateText (@NonNull final String sDE, @NonNull final String sEN)
  {
    m_aTP = TextHelper.create_DE_EN (sDE, sEN);
  }

  @Nullable
  public String getDisplayText (@NonNull final Locale aContentLocale)
  {
    return DefaultTextResolver.getTextStatic (this, m_aTP, aContentLocale);
  }
}
