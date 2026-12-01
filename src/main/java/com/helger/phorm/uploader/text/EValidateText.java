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
 * Texts of the page "Validate" and of the file check.<br>
 * Texts with arguments use the <code>MessageFormat</code> syntax, so single quotes must be doubled
 * (<code>''</code>) in these texts only.
 *
 * @author Philip Helger
 */
@Translatable
public enum EValidateText implements IHasDisplayTextWithArgs
{
  PAGE_NAME ("Prüfen", "Validate"),
  ERR_NO_FILE ("Es wurde keine Datei empfangen. Wählen Sie bis zu {0} Dateien - jede darf höchstens {1} Bytes groß sein.",
               "No file was received. Select up to {0} files - each may have at most {1} bytes."),
  ERR_TOO_MANY_FILES ("Es können höchstens {0} Dateien auf einmal geprüft werden.",
                      "At most {0} files can be checked at once."),
  TH_FILE ("Datei", "File"),
  TH_EXTENSION ("Endung", "Extension"),
  TH_VALID ("Gültig", "Valid"),
  TH_SHA256 ("SHA-256", "SHA-256"),
  TH_RESULT ("Ergebnis", "Result"),
  ALL_VALID ("Alle {0} Datei(en) sind gültig.", "All {0} file(s) are valid."),
  SOME_INVALID ("{0} von {1} Datei(en) sind nicht gültig.", "{0} of {1} file(s) are not valid."),
  INTRO ("Dateien prüfen, ohne sie hochzuladen (wie {0}). Die Dateiendung bestimmt die Prüfung: .xsd, .sch, .xslt, .xsl oder .zip.",
         "Check files without uploading them (like {0}). The file extension selects the check: .xsd, .sch, .xslt, .xsl or .zip."),
  REPO_NONE ("Keines (Verweise werden nicht aufgelöst)", "None (references are not resolved)"),
  LABEL_REPOSITORY ("Repository", "Repository"),
  HELP_REPOSITORY ("Optional: Verweise der Dateien werden gegen dieses Repository aufgelöst",
                   "Optional: references of the files are resolved against this repository"),
  NO_FILES_SELECTED ("Keine Dateien ausgewählt", "No files selected"),
  LABEL_FILES ("Dateien", "Files"),
  HELP_FILES ("Bis zu {0} Dateien mit höchstens {1} Bytes je Datei", "Up to {0} files of at most {1} bytes each"),
  BUTTON_VALIDATE ("Prüfen", "Validate"),
  MSG_NO_CHECK ("Für die Dateiendung {0} gibt es keine Prüfung", "There is no check for the file extension {0}"),
  MSG_VALID ("Die Datei ist gültig", "The file is valid"),
  MSG_NOT_VALID ("Die Datei ist nicht gültig", "The file is not valid"),
  MSG_COULD_NOT_CHECK ("Die Datei konnte nicht geprüft werden: {0}", "The file could not be checked: {0}");

  private final IMultilingualText m_aTP;

  EValidateText (@NonNull final String sDE, @NonNull final String sEN)
  {
    m_aTP = TextHelper.create_DE_EN (sDE, sEN);
  }

  @Nullable
  public String getDisplayText (@NonNull final Locale aContentLocale)
  {
    return DefaultTextResolver.getTextStatic (this, m_aTP, aContentLocale);
  }
}
