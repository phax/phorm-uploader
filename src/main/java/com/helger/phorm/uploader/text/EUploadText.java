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
 * Texts of the page "Upload", of the upload service and of the coordinate check.<br>
 * Texts with arguments use the <code>MessageFormat</code> syntax, so single quotes must be doubled
 * (<code>''</code>) in these texts only.
 *
 * @author Philip Helger
 */
@Translatable
public enum EUploadText implements IHasDisplayTextWithArgs
{
  PAGE_NAME ("Hochladen",
             "Upload"),
  ERR_NO_ROLE ("Zum Hochladen von Dateien benötigen Sie die Rolle 'uploader'.",
               "You need the role 'uploader' to upload files."),
  WARN_NO_WRITABLE_BEFORE ("Es ist kein beschreibbares Repository verfügbar. Ein Repository muss mit writable=\"true\" konfiguriert sein - siehe die Seite ",
                          "No writable repository is available. A repository must be configured with writable=\"true\" - see the page "),
  WARN_NO_WRITABLE_AFTER (".",
                         "."),
  ERR_NO_FILE ("Es wurde keine Datei empfangen. Wählen Sie eine Datei aus - sie darf auch größer sein als die erlaubten {0} Bytes.",
               "No file was received. Select a file - it may also be larger than the allowed {0} bytes."),
  ERR_SNAPSHOT_CONFIRM ("Die Version ist eine SNAPSHOT-Version: Ein vorhandenes Artefakt mit dieser Koordinate würde ersetzt. Setzen Sie die Bestätigung, um hochzuladen, und wählen Sie die Datei erneut aus.",
                        "The version is a SNAPSHOT: an existing artefact with this coordinate would be replaced. Tick the confirmation to upload, and select the file again."),
  INTRO ("Eine Datei in ein Repository hochladen oder nur prüfen (wie {0} mit und ohne {1}).",
         "Upload a file to a repository, or check it only (like {0} with and without {1})."),
  INFO_WORM ("Dies ist ein Write-once-Archiv: Es wird nie etwas gelöscht. Ein vorhandenes Artefakt kann nur ersetzt werden, wenn seine Version eine SNAPSHOT-Version ist (z. B. 1.0.0-SNAPSHOT); Release-Versionen können nie überschrieben werden. Die maximale Dateigröße beträgt {0} Bytes.",
             "This is a write-once archive: nothing is ever deleted. An existing artefact can only be replaced if its version is a SNAPSHOT version (e.g. 1.0.0-SNAPSHOT); release versions can never be overwritten. The maximum file size is {0} bytes."),
  LABEL_REPOSITORY ("Repository",
                    "Repository"),
  LABEL_GROUP_ID ("Group-ID",
                  "Group ID"),
  LABEL_ARTIFACT_ID ("Artifact-ID",
                     "Artifact ID"),
  LABEL_VERSION ("Version",
                 "Version"),
  HELP_VERSION ("Eine statische Version wie 1.0.0 oder 1.0.0-SNAPSHOT",
                "A static version like 1.0.0 or 1.0.0-SNAPSHOT"),
  LABEL_CLASSIFIER ("Classifier",
                    "Classifier"),
  HELP_CLASSIFIER ("Optional: vierter Teil der Koordinate",
                   "Optional fourth part of the coordinate"),
  LABEL_FILE ("Datei",
              "File"),
  NO_FILE_SELECTED ("Keine Datei ausgewählt",
                    "No file selected"),
  HELP_FILE ("Die Dateiendung bestimmt die Prüfung: .xsd, .sch, .xslt, .xsl oder .zip",
             "The file extension selects the check: .xsd, .sch, .xslt, .xsl or .zip"),
  LABEL_SHA256 ("Erwarteter SHA-256",
                "Expected SHA-256"),
  HELP_SHA256 ("Optional: Der Upload wird abgelehnt, wenn die Datei einen anderen Hashwert hat",
               "Optional: the upload is refused if the file has a different hash value"),
  LABEL_SNAPSHOT ("SNAPSHOT-Version",
                  "SNAPSHOT version"),
  HELP_SNAPSHOT ("Setzen Sie den Haken, um zu bestätigen, dass ein vorhandenes Artefakt mit SNAPSHOT-Version ersetzt wird (nur für SNAPSHOT-Versionen nötig)",
                 "Tick to confirm that an existing artefact with a SNAPSHOT version is replaced (needed for SNAPSHOT versions only)"),
  BUTTON_CHECK ("Nur prüfen",
                "Check only"),
  BUTTON_UPLOAD ("Hochladen",
                 "Upload"),
  RES_REPOSITORY ("Repository: ",
                  "Repository: "),
  RES_COORDINATE ("Koordinate: ",
                  "Coordinate: "),
  RES_FILE_EXT ("Dateiendung: ",
                "File extension: "),
  RES_SIZE ("Größe: {0} Bytes",
            "Size: {0} bytes"),
  RES_SHA256 ("SHA-256: ",
              "SHA-256: "),
  RES_FINDINGS ("Befunde der Prüfung:",
                "Findings of the check:"),
  OUTCOME_UPLOADED ("Hochgeladen",
                    "Uploaded"),
  OUTCOME_WOULD_UPLOAD ("Würde hochgeladen",
                        "Would be uploaded"),
  OUTCOME_REFUSED_WORM ("Abgelehnt (das Artefakt existiert und kann nicht überschrieben werden)",
                        "Refused (the artefact exists and cannot be overwritten)"),
  OUTCOME_HASH_MISMATCH ("SHA-256 stimmt nicht überein",
                         "SHA-256 mismatch"),
  OUTCOME_INVALID ("Ungültig",
                   "Invalid"),
  OUTCOME_NOT_WRITABLE ("Repository nicht beschreibbar",
                        "Repository not writable"),
  OUTCOME_TOO_LARGE ("Zu groß",
                     "Too large"),
  OUTCOME_BUSY ("Repository belegt",
                "Repository busy"),
  OUTCOME_ERROR ("Fehler",
                 "Error"),
  MSG_NOT_WRITABLE ("Das Repository ''{0}'' kann nicht beschrieben werden (siehe die Repository-Seite)",
                    "The repository ''{0}'' cannot be written (see the repository page)"),
  MSG_READ_ONLY ("Das Repository ''{0}'' ist schreibgeschützt (es ist nicht als beschreibbar konfiguriert)",
                 "The repository ''{0}'' is read-only (it is not configured as writable)"),
  MSG_NO_CHECK ("Für die Dateiendung ''{0}'' gibt es keine Prüfung - die Datei kann nicht hochgeladen werden",
                "There is no check for the file extension ''{0}'' - it cannot be uploaded"),
  MSG_EXISTS_WORM ("Das Artefakt ''{0}'' mit der Dateiendung ''{1}'' existiert bereits im Repository ''{2}'' und kann nicht überschrieben werden: Nur SNAPSHOT-Versionen dürfen überschrieben werden",
                   "The artefact ''{0}'' with file extension ''{1}'' already exists in the repository ''{2}'' and cannot be overwritten: only SNAPSHOT versions may be overwritten"),
  MSG_NOT_VALID ("Die Datei ist nicht gültig - es wurde nichts hochgeladen",
                 "The file is not valid - nothing was uploaded"),
  MSG_WOULD_OVERWRITE ("Nur prüfen: Alle Prüfungen waren erfolgreich, das vorhandene SNAPSHOT-Artefakt würde überschrieben",
                       "Check only: all checks passed, the existing SNAPSHOT artefact would be overwritten"),
  MSG_WOULD_UPLOAD ("Nur prüfen: Alle Prüfungen waren erfolgreich, das Artefakt würde hochgeladen",
                    "Check only: all checks passed, the artefact would be uploaded"),
  MSG_CREATED_MEANTIME ("Das Artefakt ''{0}'' wurde in der Zwischenzeit angelegt und kann nicht überschrieben werden",
                        "The artefact ''{0}'' was created in the meantime and cannot be overwritten"),
  MSG_REFUSED ("Die Datei wurde abgelehnt: {0}",
               "The file was refused: {0}"),
  MSG_WRITE_FAILED ("Das Schreiben in das Repository ist fehlgeschlagen: {0}",
                    "Writing to the repository failed: {0}"),
  MSG_OVERWRITTEN ("Das vorhandene SNAPSHOT-Artefakt wurde überschrieben",
                   "The existing SNAPSHOT artefact was overwritten"),
  MSG_UPLOADED ("Das Artefakt wurde hochgeladen",
                "The artefact was uploaded"),
  MSG_NO_EXTENSION ("Die Datei hat keine Dateiendung - sie bestimmt die Prüfung und ist Teil des Repository-Schlüssels",
                    "The file has no file extension - it selects the check and is part of the repository key"),
  MSG_EXT_NOT_HERE ("Dateien mit der Dateiendung ''{0}'' können hier nicht hochgeladen werden. Der Status eines VES wird auf der Seite ''VES-Status'' geändert",
                    "Files with the file extension ''{0}'' cannot be uploaded here. The status of a VES is changed on the page ''VES status''"),
  MSG_NO_REPOSITORY ("Es wurde kein Repository ausgewählt",
                     "No repository was selected"),
  MSG_HASH_MISMATCH ("Der SHA-256-Hashwert der Datei ist {0}, erwartet wurde {1}",
                     "The SHA-256 hash value of the file is {0} but {1} was expected"),
  MSG_UNEXPECTED ("Ein unerwarteter Fehler ist aufgetreten",
                  "An unexpected error occurred"),
  COORD_MISSING ("Es wurde keine Koordinate angegeben",
                 "No coordinate was provided"),
  COORD_INVALID ("''{0}'' ist keine gültige Koordinate - erwartet wird ''groupID:artifactID:version[:classifier]''",
                 "''{0}'' is not a valid coordinate - expected ''groupID:artifactID:version[:classifier]''"),
  COORD_PSEUDO_VERSION ("Die Koordinate ''{0}'' muss eine statische Version verwenden, keine Pseudo-Version",
                        "The coordinate ''{0}'' must use a static version, not a pseudo version");

  private final IMultilingualText m_aTP;

  EUploadText (@NonNull final String sDE, @NonNull final String sEN)
  {
    m_aTP = TextHelper.create_DE_EN (sDE, sEN);
  }

  @Nullable
  public String getDisplayText (@NonNull final Locale aContentLocale)
  {
    return DefaultTextResolver.getTextStatic (this, m_aTP, aContentLocale);
  }
}
