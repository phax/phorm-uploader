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
 * Texts of the VES status page and service, in German and English. Texts with arguments must double
 * single quotes (rule of <code>MessageFormat</code>).
 *
 * @author Philip Helger
 */
@Translatable
public enum EVesStatusText implements IHasDisplayTextWithArgs
{
  PAGE_NAME ("VES-Status", "VES status"),
  OP_ADD_STATUS ("Statusdatei hinzufügen", "Add status file"),
  OP_DEPRECATE ("Als veraltet markieren", "Deprecate"),
  OP_REVERT_DEPRECATION ("Markierung aufheben", "Revert deprecation"),
  OP_VALIDITY ("Gültigkeitsdaten festlegen", "Set validity dates"),
  OUTCOME_CHANGED ("Geändert", "Changed"),
  OUTCOME_UNCHANGED ("Nichts geändert", "Nothing changed"),
  OUTCOME_REFUSED ("Abgelehnt", "Refused"),
  OUTCOME_HASH_MISMATCH ("SHA-256 stimmt nicht überein", "SHA-256 mismatch"),
  OUTCOME_TOO_LARGE ("Zu groß", "Too large"),
  OUTCOME_NOT_WRITABLE ("Repository nicht beschreibbar", "Repository not writable"),
  OUTCOME_BUSY ("Repository belegt", "Repository busy"),
  OUTCOME_ERROR ("Fehler", "Error"),
  WARN_HASH_MISMATCH ("Der Hashwert der Statusdatei stimmt nicht mit ihrem Inhalt überein - sie wurde möglicherweise manipuliert.",
                      "The hash value of the status file does not match its content - it may have been tampered with."),
  WARN_HASH_UNVERIFIED ("Der Hashwert der Statusdatei konnte nicht geprüft werden ({0}).",
                        "The hash value of the status file could not be verified ({0})."),
  WARN_UNREADABLE ("Die Statusdatei existiert, kann aber nicht als VES-Status gelesen werden.",
                   "The status file exists but cannot be read as a VES status."),
  WARN_HASH_MISMATCH_UNREADABLE ("Der Hashwert der Statusdatei stimmt nicht mit ihrem Inhalt überein - sie wurde möglicherweise manipuliert. Die Statusdatei existiert, kann aber nicht als VES-Status gelesen werden.",
                                 "The hash value of the status file does not match its content - it may have been tampered with. The status file exists but cannot be read as a VES status."),
  WARN_HASH_UNVERIFIED_UNREADABLE ("Der Hashwert der Statusdatei konnte nicht geprüft werden ({0}). Die Statusdatei existiert, kann aber nicht als VES-Status gelesen werden.",
                                   "The hash value of the status file could not be verified ({0}). The status file exists but cannot be read as a VES status."),
  MSG_AUTHOR_EMPTY ("Der Autor der Änderung darf nicht leer sein", "The author of the change must not be empty"),
  MSG_NOT_WRITABLE ("Das Repository ''{0}'' kann nicht beschrieben werden (siehe die Repository-Seite)",
                    "The repository ''{0}'' cannot be written (see the repository page)"),
  MSG_READ_ONLY ("Das Repository ''{0}'' ist schreibgeschützt (es ist nicht als beschreibbar konfiguriert)",
                 "The repository ''{0}'' is read-only (it is not configured as writable)"),
  MSG_VES_NOT_FOUND ("Das VES ''{0}'' existiert nicht im Repository ''{1}''",
                     "The VES ''{0}'' does not exist in the repository ''{1}''"),
  MSG_UNEXPECTED_ERROR ("Ein unerwarteter Fehler ist aufgetreten", "An unexpected error occurred"),
  MSG_OPERATION_REFUSED_WITH ("Die Operation wurde abgelehnt: {0}", "The operation was refused: {0}"),
  MSG_OPERATION_REFUSED ("Die Operation wurde abgelehnt", "The operation was refused"),
  MSG_WRITE_FAILED ("Das Schreiben in das Repository ist fehlgeschlagen", "Writing to the repository failed"),
  MSG_ADD_STATUS_DONE ("Der Status wurde hochgeladen (''{0}'')", "The status was uploaded (''{0}'')"),
  MSG_DEPRECATE_CHANGED ("Das VES wurde als veraltet markiert (''{0}'')", "The VES was marked as deprecated (''{0}'')"),
  MSG_DEPRECATE_UNCHANGED ("Das VES war bereits als veraltet markiert (''{0}'')",
                           "The VES was already deprecated (''{0}'')"),
  MSG_UNDEPRECATE_CHANGED ("Die Markierung des VES als veraltet wurde aufgehoben (''{0}'')",
                           "The deprecation of the VES was reverted (''{0}'')"),
  MSG_UNDEPRECATE_UNCHANGED ("Das VES war nicht als veraltet markiert (''{0}'')",
                             "The VES was not deprecated (''{0}'')"),
  MSG_VALIDITY_CHANGED ("Die Gültigkeitsdaten des VES wurden aktualisiert (''{0}'')",
                        "The validity dates of the VES were updated (''{0}'')"),
  MSG_VALIDITY_UNCHANGED ("Das VES hatte bereits die angegebenen Gültigkeitsdaten (''{0}'')",
                          "The VES already had the provided validity dates (''{0}'')"),
  MSG_REPLACEMENT_INVALID ("Der Ersatz: {0}", "The replacement: {0}"),
  MSG_REPLACEMENT_NOT_FOUND ("Das Ersatz-VES ''{0}'' existiert nicht im Repository ''{1}''",
                             "The replacement VES ''{0}'' does not exist in the repository ''{1}''"),
  MSG_VALIDITY_REQUIRED ("Mindestens einer der Werte Beginn und Ende der Gültigkeit ist erforderlich",
                         "At least one of the start and the end of the validity is required"),
  MSG_VALIDITY_ORDER ("Der Beginn der Gültigkeit darf nicht nach ihrem Ende liegen",
                      "The start of the validity must not be after its end"),
  MSG_HASH_DIFFERENT ("Der SHA-256-Hashwert der Datei ist {0}, erwartet wurde aber {1}",
                      "The SHA-256 hash value of the file is {0} but {1} was expected"),
  MSG_NOT_A_STATUS ("Die Datei kann nicht als VES-Status gelesen werden", "The file cannot be read as a VES status"),
  MSG_NO_VESID ("Die Statusdatei enthält keine gültige VESID mit einer statischen Version",
                "The status file has no valid VESID with a static version"),
  MSG_STATUS_NOT_VALID ("Die Statusdatei ist nicht gültig - es wurde nichts hochgeladen",
                        "The status file is not valid - nothing was uploaded"),
  MSG_NOT_STORED ("Die Statusdatei konnte nicht gespeichert werden", "The status file could not be stored"),
  MSG_STATUS_REFUSED ("Die Statusdatei wurde abgelehnt: {0}", "The status file was refused: {0}"),
  MSG_HISTORY_MODIFIED ("Die Historie des neuen Status beginnt nicht mit der unveränderten Historie des bestehenden Status - Einträge der Historie dürfen nur hinzugefügt werden",
                        "The history of the new status does not start with the unchanged history of the existing status - history items may only be added"),
  MSG_EXISTING_HASH_MISMATCH ("Der Hashwert der bestehenden Statusdatei stimmt nicht mit ihrem Inhalt überein oder kann nicht geprüft werden - sie wurde möglicherweise manipuliert",
                              "The hash value of the existing status file does not match its content or cannot be verified - it may have been tampered with"),
  MSG_EXISTING_UNREADABLE ("Die bestehende Statusdatei kann nicht als VES-Status gelesen werden",
                           "The existing status file cannot be read as a VES status"),
  MSG_RESULT_NOT_VALID ("Der resultierende Status ist nicht gültig", "The resulting status is not valid"),
  MSG_ALREADY_EXISTS ("Der Status existiert bereits und darf nicht überschrieben werden",
                      "The status already exists and must not be overwritten"),
  MSG_STATUS_REPLACED ("Der Status von ''{0}'' wurde ersetzt", "The status of ''{0}'' was replaced"),
  MSG_STATUS_UPLOADED ("Der Status von ''{0}'' wurde hochgeladen", "The status of ''{0}'' was uploaded"),
  DT_LATEST_ACTIVE ("Der Zeitpunkt für latest-active", "The time for latest-active"),
  DT_VALID_FROM ("Der Beginn der Gültigkeit", "The start of the validity"),
  DT_VALID_TO ("Das Ende der Gültigkeit", "The end of the validity"),
  ERR_DATETIME ("{0} ''{1}'' ist kein gültiges Datum mit Uhrzeit und Offset, z. B. 2026-12-31T23:59:59Z.",
                "{0} ''{1}'' is not a valid date and time with offset, e.g. 2026-12-31T23:59:59Z."),
  FINDINGS ("Ergebnisse der Prüfung:", "Findings of the check:"),
  LABEL_CONFIRMATION ("Bestätigung", "Confirmation"),
  INTRO_SELECT ("Wählen Sie ein VES aus einem Repository aus. Die VESID lautet {0}. Eingebaute VES von phorm werden hier nicht angezeigt: Ihr Status wird von dieser Anwendung nicht geändert.",
                "Select a VES of a repository. The VESID is {0}. Built-in VES of phorm are not shown here: their status is not changed by this application."),
  LABEL_REPOSITORY ("Repository", "Repository"),
  LABEL_GROUP_ID ("Gruppen-ID", "Group ID"),
  LABEL_ARTIFACT_ID ("Artefakt-ID", "Artifact ID"),
  LABEL_VERSION ("Version", "Version"),
  HELP_VERSION ("Eine statische Version; leer lassen, um nur latest, latest-release und latest-active aufzulösen",
                "A static version; leave it empty to only resolve latest, latest-release and latest-active"),
  BUTTON_SHOW ("Anzeigen", "Show"),
  INFO_NO_TOC ("Das Repository ''{0}'' hat kein Inhaltsverzeichnis der obersten Ebene, daher können Gruppen und Artefakte nicht aufgelistet werden. Geben Sie stattdessen die Gruppen-ID, die Artefakt-ID und die Version ein.",
               "The repository ''{0}'' has no top-level table of contents, so groups and artifacts cannot be listed. Enter the group ID, the artifact ID and the version instead."),
  TOP_LEVEL_GROUPS ("Gruppen der obersten Ebene:", "Top level groups:"),
  GROUP_HEADER ("Gruppe {0}:", "Group {0}:"),
  NOTHING_FOUND ("Nichts gefunden.", "Nothing found."),
  GROUP_PREFIX ("Gruppe: ", "Group: "),
  ARTIFACT_PREFIX ("Artefakt: ", "Artifact: "),
  BACK_TO_TOP ("Zurück zur obersten Ebene", "Back to the top level"),
  WARN_NO_VERSION ("Das Repository enthält keine Version von ''{0}''.",
                   "The repository contains no version of ''{0}''."),
  VERSIONS_OF ("Versionen von {0}:", "Versions of {0}:"),
  TH_COORDINATE ("Koordinate", "Coordinate"),
  TH_PUBLISHED ("Veröffentlicht", "Published"),
  TH_LATEST ("Neueste", "Latest"),
  VAL_LATEST ("neueste", "latest"),
  VAL_LATEST_RELEASE ("neueste Release", "latest release"),
  LINK_SELECT ("Auswählen", "Select"),
  RESOLUTION ("Auflösung von {0} (wie {1}, {2}, {3})", "Resolution of {0} (like {1}, {2}, {3})"),
  ROW_LATEST ("latest (einschließlich SNAPSHOT-Versionen)", "latest (including SNAPSHOT versions)"),
  ROW_LATEST_RELEASE ("latest-release (keine SNAPSHOT-Versionen)", "latest-release (no SNAPSHOT versions)"),
  ROW_LATEST_ACTIVE ("latest-active am {0} (als veraltet markierte, noch nicht gültige und abgelaufene Versionen werden übersprungen; eine Version ohne Status ist aktiv)",
                     "latest-active at {0} (deprecated, not yet valid and expired versions are skipped; a version without status is active)"),
  LABEL_CHECK_TIME ("Prüfzeitpunkt für latest-active", "Check time for latest-active"),
  HELP_CHECK_TIME ("Optional, z. B. 2026-06-01T00:00:00Z. Standard: jetzt",
                   "Optional, e.g. 2026-06-01T00:00:00Z. Default: now"),
  BUTTON_RESOLVE ("Auflösen", "Resolve"),
  VAL_NONE ("keine", "none"),
  STATUS_OF ("Status von {0}:", "Status of {0}:"),
  WARN_VES_NOT_FOUND ("Das VES ''{0}'' existiert nicht im Repository ''{1}''. Der Status wird nur für VES des gewählten Repositorys behandelt, nie für eingebaute.",
                      "The VES ''{0}'' does not exist in the repository ''{1}''. The status is only handled for VES of the selected repository, never for built-in ones."),
  ROW_VESID ("VESID", "VESID"),
  ROW_STATUS_FILE ("Statusdatei", "Status file"),
  VAL_STATUS_EXISTS ("Vorhanden", "Exists"),
  VAL_STATUS_NONE ("Keine - das VES ist aktiv", "None - the VES is active"),
  ROW_DEPRECATED ("Als veraltet markiert", "Deprecated"),
  ROW_DEPRECATION_REASON ("Grund für die Markierung als veraltet", "Deprecation reason"),
  ROW_REPLACEMENT ("Ersatz", "Replacement"),
  ROW_VALID_FROM ("Gültig ab", "Valid from"),
  ROW_VALID_TO ("Gültig bis", "Valid to"),
  ROW_LAST_MODIFIED ("Status zuletzt geändert", "Status last modified"),
  HISTORY ("Verlauf:", "History:"),
  TH_DATETIME ("Datum und Uhrzeit", "Date and time"),
  TH_AUTHOR ("Autor", "Author"),
  TH_CHANGE ("Änderung", "Change"),
  DEPRECATE_INTRO ("Dieses VES als veraltet markieren (wie {0}).", "Deprecate this VES (like {0})."),
  LABEL_REASON ("Grund", "Reason"),
  HELP_REPLACEMENT ("Optional: VESID des VES, das dieses ersetzt; es muss in diesem Repository existieren",
                    "Optional VESID of the VES that replaces this one; it must exist in this repository"),
  CONFIRM_DEPRECATE ("Zur Bestätigung ankreuzen: ''{0}'' wird als veraltet markiert. Ein als veraltet markiertes VES wird nicht mehr als latest-active verwendet. Die Änderung kann rückgängig gemacht werden.",
                     "Tick to confirm: ''{0}'' is marked as deprecated. A deprecated VES is no longer used as latest-active. The change can be reverted."),
  BUTTON_DEPRECATE ("Als veraltet markieren", "Deprecate"),
  UNDEPRECATE_INTRO ("Die Markierung dieses VES als veraltet aufheben (wie {0}). Der Grund und der Ersatz werden entfernt.",
                     "Revert the deprecation of this VES (like {0}). The deprecation reason and the replacement are removed."),
  CONFIRM_UNDEPRECATE ("Zur Bestätigung ankreuzen: Die Markierung von ''{0}'' als veraltet wird aufgehoben.",
                       "Tick to confirm: the deprecation of ''{0}'' is reverted."),
  BUTTON_UNDEPRECATE ("Markierung aufheben", "Revert deprecation"),
  VALIDITY_INTRO ("Die Gültigkeitsdaten dieses VES festlegen (wie {0}). Mindestens ein Datum ist erforderlich; ein leer gelassenes Datum wird nicht geändert.",
                  "Set the validity dates of this VES (like {0}). At least one date is required; a date that is left empty is not changed."),
  HELP_VALID_FROM ("z. B. 2026-01-01T00:00:00Z", "e.g. 2026-01-01T00:00:00Z"),
  HELP_VALID_TO ("z. B. 2026-12-31T23:59:59Z", "e.g. 2026-12-31T23:59:59Z"),
  CONFIRM_VALIDITY ("Zur Bestätigung ankreuzen: Die Gültigkeitsdaten von ''{0}'' werden geändert.",
                    "Tick to confirm: the validity dates of ''{0}'' are changed."),
  BUTTON_VALIDITY ("Gültigkeit festlegen", "Set validity"),
  ADD_STATUS_INTRO ("Eine Statusdatei für ein VES hochladen (wie {0}). Die VESID wird aus der Datei übernommen. Achtung: Hat das VES bereits einen Status, wird dieser einschließlich seines Verlaufs ersetzt. Um einen vorhandenen Status zu ändern und seinen Verlauf zu behalten, verwenden Sie die Operationen für dieses VES. Die maximale Dateigröße beträgt {1} Bytes.",
                    "Upload a status file for a VES (like {0}). The VESID is taken from the file. Warning: if the VES already has a status, it is replaced including its history. To change an existing status and keep its history use the operations for that VES. The maximum file size is {1} bytes."),
  LABEL_STATUS_FILE ("Statusdatei", "Status file"),
  NO_FILE_SELECTED ("Keine Datei ausgewählt", "No file selected"),
  LABEL_EXPECTED_SHA256 ("Erwarteter SHA-256", "Expected SHA-256"),
  HELP_EXPECTED_SHA256 ("Optional: Das Hochladen wird abgelehnt, wenn die Datei einen anderen Hashwert hat",
                        "Optional: the upload is refused if the file has a different hash value"),
  CONFIRM_ADD_STATUS ("Zur Bestätigung ankreuzen, dass die Statusdatei im Repository ''{0}'' gespeichert wird.",
                      "Tick to confirm that the status file is stored in the repository ''{0}''."),
  BUTTON_ADD_STATUS ("Status hochladen", "Upload status"),
  ERR_NOT_CONFIRMED ("Die Operation wurde nicht ausgeführt: Bitte kreuzen Sie die Bestätigung an.",
                     "The operation was not executed: please tick the confirmation."),
  ERR_NO_FILE ("Es wurde keine Datei empfangen. Wählen Sie eine Datei aus - sie ist möglicherweise auch größer als die erlaubten {0} Bytes.",
               "No file was received. Select a file - it may also be larger than the allowed {0} bytes."),
  ERR_UNKNOWN_OPERATION ("Unbekannte Operation.", "Unknown operation."),
  WARN_NO_REPOSITORY_BEFORE ("Es ist kein Repository verfügbar. Siehe die Seite ",
                             "No repository is available. See the page "),
  WARN_NO_REPOSITORY_AFTER (".", "."),
  ERR_ROLE_UPLOADER ("Sie benötigen die Rolle 'uploader', um den Status eines VES zu ändern.",
                     "You need the role 'uploader' to change the status of a VES."),
  INFO_REPO_READ_ONLY ("Das Repository ''{0}'' ist schreibgeschützt: Der Status kann nicht geändert werden.",
                       "The repository ''{0}'' is read-only: the status cannot be changed.");

  private final IMultilingualText m_aTP;

  EVesStatusText (@NonNull final String sDE, @NonNull final String sEN)
  {
    m_aTP = TextHelper.create_DE_EN (sDE, sEN);
  }

  @Nullable
  public String getDisplayText (@NonNull final Locale aContentLocale)
  {
    return DefaultTextResolver.getTextStatic (this, m_aTP, aContentLocale);
  }
}
