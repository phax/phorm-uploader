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
 * Texts of the pages of the publishing wizards "Publish XSD" and "Publish Schematron / XSLT".<br>
 * Texts with arguments use the <code>MessageFormat</code> syntax, so single quotes must be doubled
 * (<code>''</code>) in these texts only.
 *
 * @author Philip Helger
 */
@Translatable
public enum EWizardText implements IHasDisplayTextWithArgs
{
  // Page names
  PAGE_NAME_XSD ("XSD veröffentlichen",
                 "Publish XSD"),
  PAGE_NAME_SCHEMATRON ("Schematron / XSLT veröffentlichen",
                        "Publish Schematron / XSLT"),
  // Shared parts
  ERR_ROLE_XSD ("Sie benötigen die Rolle 'uploader', um ein XSD zu veröffentlichen.",
                "You need the role 'uploader' to publish an XSD."),
  ERR_ROLE_SCHEMATRON ("Sie benötigen die Rolle 'uploader', um ein Schematron oder ein XSLT zu veröffentlichen.",
                       "You need the role 'uploader' to publish a Schematron or an XSLT."),
  WARN_NO_WRITABLE_REPOSITORY_BEFORE ("Es ist kein beschreibbares Repository verfügbar. Ein Repository muss mit writable=\"true\" konfiguriert werden - siehe die Seite ",
                                     "No writable repository is available. A repository must be configured with writable=\"true\" - see the page "),
  WARN_NO_WRITABLE_REPOSITORY_AFTER (".",
                                    "."),
  PLAN_ERRORS ("Die Prüfungen haben Probleme gefunden - es kann nichts geschrieben werden:",
               "The checks found problems - nothing can be written:"),
  PLAN_WARNINGS ("Warnungen:",
                 "Warnings:"),
  TH_STEP ("Schritt",
           "Step"),
  TH_ARTEFACT ("Artefakt",
               "Artefact"),
  TH_SIZE ("Größe",
           "Size"),
  TH_SHA256 ("SHA-256",
             "SHA-256"),
  TH_STATE ("Zustand",
            "State"),
  TH_RESULT ("Ergebnis",
             "Result"),
  TH_DETAILS ("Details",
              "Details"),
  PLAN_STEP_VES ("{0} (zuletzt): VES",
                 "{0} (last): VES"),
  PLAN_STEP_RESOURCE ("{0}: Ressource",
                      "{0}: resource"),
  PLAN_SIZE ("{0} Bytes",
             "{0} bytes"),
  PLAN_WHAT_IS_WRITTEN ("Das würde geschrieben - zuerst die Ressource, zuletzt das VES:",
                        "What would be written - the resource first, the VES last:"),
  PLAN_GENERATED_VES ("Das erzeugte VES:",
                      "The generated VES:"),
  PLAN_NOTHING_TO_DO ("Alles ist bereits mit identischem Inhalt vorhanden - es gibt nichts zu veröffentlichen.",
                      "Everything is already present with identical content - there is nothing to publish."),
  PLAN_OVERWRITE_CONFIRM ("Ein vorhandenes SNAPSHOT-Artefakt würde ersetzt. Setzen Sie die Bestätigung, um zu veröffentlichen.",
                          "An existing SNAPSHOT artefact would be replaced. Tick the confirmation to publish."),
  PLAN_ALL_OK ("Alle Prüfungen waren erfolgreich. Es wurde noch nichts geschrieben - klicken Sie auf „Veröffentlichen“, um die Dateien zu schreiben.",
               "All checks passed. Nothing was written yet - click 'Publish' to write the files."),
  RESULT_PROBLEMS ("Probleme:",
                   "Problems:"),
  ERR_FILE_TOO_LARGE ("Die Datei hat {0} Bytes, erlaubt sind höchstens {1} Bytes.",
                      "The file has {0} bytes but at most {1} bytes are allowed."),
  ERR_FILE_NOT_READ ("Die Datei konnte nicht gelesen werden.",
                     "The file could not be read."),
  ERR_NO_FILE ("Es wurde keine Datei empfangen. Wählen Sie {0} aus - sie war möglicherweise auch größer als die erlaubten {1} Bytes.",
               "No file was received. Select {0} - it may also be larger than the allowed {1} bytes."),
  FILE_KINDS_XSD ("eine .xsd- oder .zip-Datei",
                  "an .xsd or .zip file"),
  FILE_KINDS_SCHEMATRON ("eine .sch-, .zip-, .xslt- oder .xsl-Datei",
                         "an .sch, .zip, .xslt or .xsl file"),
  ERR_NOT_CHECKED ("Die Eingaben wurden in diesem Formular nicht erfolgreich geprüft (oder haben sich seitdem geändert). Klicken Sie zuerst auf „Prüfen“, sehen Sie sich die Vorschau an und veröffentlichen Sie dann.",
                   "The input was not checked successfully in this form (or it changed since). Click 'Check' first, look at the preview, then publish."),
  LABEL_BASE_VES ("Basis-VES",
                  "Base VES"),
  OPTION_THIS_REPOSITORY ("dieses Repository",
                          "this repository"),
  OPTION_BUILT_IN ("in phorm eingebaut",
                   "built into phorm"),
  HELP_BASE_VES ("Optional: ein VES, das zuerst ausgeführt wird (groupID:artifactID:version).",
                 "Optional: a VES that is executed first (groupID:artifactID:version)."),
  HELP_BASE_VES_BOTH ("Ein VES dieses Repositorys oder ein in phorm eingebauter Regelsatz.",
                      "A VES of this repository or a rule set built into phorm."),
  HELP_BASE_VES_UNAVAILABLE ("Ein VES dieses Repositorys. Die in phorm eingebauten Regelsätze sind derzeit nicht verfügbar: {0}",
                             "A VES of this repository. The rule sets built into phorm are not available right now: {0}"),
  HELP_BASE_VES_NOT_CONFIGURED ("Ein VES dieses Repositorys. Für in phorm eingebaute Regelsätze wird die Konfigurationseigenschaft 'phorm.uploader.phorm.url' benötigt.",
                                "A VES of this repository. Rule sets built into phorm need the configuration property 'phorm.uploader.phorm.url'."),
  HELP_BASE_VES_SUGGESTIONS ("Beginnen Sie mit der Eingabe, um Vorschläge zu sehen.",
                             "Start typing to see the suggestions."),
  SUGGEST_NO_RELEASE ("Es existiert noch keine Release-Version dieses VES - Vorschlag: {0}",
                      "No release version of this VES exists yet - suggestion: {0}"),
  SUGGEST_BASE ("Höchste Release-Version: {0} - nächste Micro-Version: {1}, nächste Minor-Version: {2}, nächste Major-Version: {3} (eine SNAPSHOT-Version ist nie die Basis)",
                "Highest release version: {0} - next micro: {1}, next minor: {2}, next major: {3} (a SNAPSHOT version is never the base)"),
  // Form (both wizards)
  INFO_PREFILLED_XSD ("Die Werte wurden aus dem VES ''{0}'' übernommen. Es wird keine Datei kopiert: wählen Sie das XSD oder die ZIP-Datei aus und wählen Sie eine neue Version.",
                      "The values were taken from the VES ''{0}''. No file is copied: select the XSD or ZIP and choose a new version."),
  INFO_PREFILLED_SCHEMATRON ("Die Werte wurden aus dem VES ''{0}'' übernommen. Es wird keine Datei kopiert: wählen Sie das Schematron, die ZIP-Datei oder das XSLT aus und wählen Sie eine neue Version.",
                             "The values were taken from the VES ''{0}''. No file is copied: select the Schematron, ZIP or XSLT and choose a new version."),
  PREFILL_INTRO ("Von einem vorhandenen VES des Repositorys ausgehen („Formular vorbefüllen“): die Werte des Formulars werden daraus übernommen; es wird keine Datei kopiert.",
                 "Start from an existing VES of the repository (\"form prefill\"): the values of the form are taken from it; no file is copied."),
  LABEL_REPOSITORY ("Repository",
                    "Repository"),
  LABEL_EXISTING_VES ("Vorhandenes VES",
                      "Existing VES"),
  HELP_PREFILL_XSD ("groupID:artifactID:version - nur ein VES mit einem XSD",
                    "groupID:artifactID:version - only a VES with an XSD"),
  HELP_PREFILL_SCHEMATRON ("groupID:artifactID:version - nur ein VES mit genau einem Schematron-Abschnitt",
                           "groupID:artifactID:version - only a VES with exactly one Schematron section"),
  BUTTON_PREFILL ("Vorbefüllen",
                  "Prefill"),
  INTRO_XSD_1 ("Laden Sie ein XML-Schema (",
               "Upload an XML Schema ("),
  INTRO_XSD_2 (") oder eine ZIP-Datei (",
               ") or a ZIP ("),
  INTRO_XSD_3 (") mit dem XML-Schema und allen XML-Schemas, die es einbindet oder importiert, hoch. Das VES wird nach der Datei erzeugt und hochgeladen. Klicken Sie zuerst auf „Prüfen“ für die Vorschau, dann auf „Veröffentlichen“.",
               ") with the XML Schema and all XML Schemas it includes or imports. The VES is generated and uploaded after the file. First click 'Check' for the preview, then 'Publish'."),
  INTRO_SCHEMATRON_1 ("Laden Sie ein Schematron (",
                      "Upload a Schematron ("),
  INTRO_SCHEMATRON_2 ("), eine ZIP-Datei (",
                      "), a ZIP ("),
  INTRO_SCHEMATRON_3 (") mit einem Schematron und allen Dateien, die es einbindet, oder ein einzelnes XSLT (",
                      ") with a Schematron and all the files it includes, or a single XSLT ("),
  INTRO_SCHEMATRON_OR ("oder",
                       "or"),
  INTRO_SCHEMATRON_4 (") hoch. Das VES wird nach der Datei erzeugt und hochgeladen. Klicken Sie zuerst auf „Prüfen“ für die Vorschau, dann auf „Veröffentlichen“.",
                      "). The VES is generated and uploaded after the file. First click 'Check' for the preview, then 'Publish'."),
  INFO_XSD ("Dies ist ein Archiv, das nur beschrieben wird (write once): es wird nie etwas gelöscht. Ein vorhandenes Artefakt kann nur ersetzt werden, wenn seine Version eine SNAPSHOT-Version ist (z. B. 1.0.0-SNAPSHOT). Die maximale Dateigröße beträgt {0} Bytes.",
            "This is a write-once archive: nothing is ever deleted. An existing artefact can only be replaced if its version is a SNAPSHOT version (e.g. 1.0.0-SNAPSHOT). The maximum file size is {0} bytes."),
  INFO_SCHEMATRON ("Die Includes und abstrakten Patterns einer ZIP-Datei werden im Speicher zu einem Schematron aufgelöst: das gespeicherte (oder transpilierte) Ergebnis ist nicht identisch mit der Hauptdatei der ZIP-Datei. Ein XSLT muss eine einzelne Datei ohne xsl:include und xsl:import sein. Dies ist ein Archiv, das nur beschrieben wird (write once): es wird nie etwas gelöscht. Ein vorhandenes Artefakt kann nur ersetzt werden, wenn seine Version eine SNAPSHOT-Version ist (z. B. 1.0.0-SNAPSHOT). Die maximale Dateigröße beträgt {0} Bytes.",
                   "The includes and abstract patterns of a ZIP are resolved in memory into one Schematron: what is stored (or transpiled) is not identical to the main file of the ZIP. An XSLT must be a single file without xsl:include and xsl:import. This is a write-once archive: nothing is ever deleted. An existing artefact can only be replaced if its version is a SNAPSHOT version (e.g. 1.0.0-SNAPSHOT). The maximum file size is {0} bytes."),
  LABEL_GROUP_ID ("Gruppen-ID",
                  "Group ID"),
  HELP_GROUP_ID ("Die Gruppe des VES und der Ressource",
                 "The group of the VES and of the resource"),
  LABEL_VES_ARTIFACT_ID ("Artefakt-ID des VES",
                         "VES artifact ID"),
  LABEL_VES_VERSION ("Version des VES",
                     "VES version"),
  HELP_VERSION ("Eine statische Version wie 1.0.0 oder 1.0.0-SNAPSHOT.",
                "A static version like 1.0.0 or 1.0.0-SNAPSHOT."),
  LABEL_NAME ("Name",
              "Name"),
  HELP_NAME ("Der Anzeigename des VES",
             "The display name of the VES"),
  LABEL_RELEASED ("Veröffentlichungsdatum",
                  "Release date"),
  HELP_RELEASED ("Optional, yyyy-MM-dd",
                 "Optional, yyyy-MM-dd"),
  LABEL_SPDX ("SPDX-ID der Lizenz",
              "License SPDX ID"),
  HELP_SPDX ("Optional, z. B. Apache-2.0; der Name wird der SPDX-Liste entnommen",
             "Optional, e.g. Apache-2.0; the name is taken from the SPDX list"),
  LABEL_LICENSE_NAME ("Name der Lizenz",
                      "License name"),
  HELP_LICENSE_NAME ("Optional, nur ohne SPDX-ID erforderlich",
                     "Optional, only needed without an SPDX ID"),
  LABEL_RES_ARTIFACT_ID ("Artefakt-ID der Ressource",
                         "Resource artifact ID"),
  HELP_RES_ARTIFACT_ID_XSD ("Optional, Standard ist <Artefakt-ID des VES>-xsd",
                            "Optional, default <VES artifact ID>-xsd"),
  HELP_RES_ARTIFACT_ID_SCHEMATRON ("Optional, Standard ist <Artefakt-ID des VES>-sch (Schematron unverändert) oder <Artefakt-ID des VES>-xslt",
                                   "Optional, default <VES artifact ID>-sch (Schematron as is) or <VES artifact ID>-xslt"),
  LABEL_RES_VERSION ("Version der Ressource",
                     "Resource version"),
  HELP_RES_VERSION ("Optional, Standard ist die Version des VES",
                    "Optional, default the VES version"),
  LABEL_MAIN_XSD ("Haupt-XML-Schema",
                  "Main XML Schema"),
  HELP_MAIN_XSD ("Nur für eine ZIP-Datei: der Pfad des Haupt-XML-Schemas innerhalb der ZIP-Datei, das die anderen einbindet oder importiert. Nicht erforderlich, wenn die ZIP-Datei genau ein XML-Schema enthält.",
                 "Only for a ZIP: the path of the main XML Schema inside the ZIP, the one that includes or imports the others. Not needed if the ZIP contains exactly one XML Schema."),
  HELP_MAIN_XSD_CANDIDATES ("XML-Schemas in der ZIP-Datei: {0}.",
                            "XML Schemas in the ZIP: {0}."),
  LABEL_MAIN_SCHEMATRON ("Haupt-Schematron",
                         "Main Schematron"),
  HELP_MAIN_SCHEMATRON ("Nur für eine ZIP-Datei: der Pfad des Haupt-Schematrons innerhalb der ZIP-Datei, das die anderen einbindet. Nicht erforderlich, wenn die ZIP-Datei genau ein Schematron enthält.",
                        "Only for a ZIP: the path of the main Schematron inside the ZIP, the one that includes the others. Not needed if the ZIP contains exactly one Schematron."),
  HELP_MAIN_SCHEMATRON_CANDIDATES ("Schematrons in der ZIP-Datei: {0}.",
                                   "Schematrons in the ZIP: {0}."),
  LABEL_FILE ("Datei",
              "File"),
  PLACEHOLDER_NO_FILE ("Keine Datei ausgewählt",
                       "No file selected"),
  HELP_FILE_XSD ("Eine .xsd- oder .zip-Datei",
                 "An .xsd or a .zip file"),
  HELP_FILE_SCHEMATRON ("Eine .sch-, .zip-, .xslt- oder .xsl-Datei",
                        "An .sch, .zip, .xslt or .xsl file"),
  HELP_FILE_KEPT ("Die Datei ''{0}'' ({1} Bytes) wird für diesen Assistenten vorgehalten. Wählen Sie nur dann eine Datei aus, wenn Sie sie ersetzen möchten.",
                  "The file ''{0}'' ({1} bytes) is kept for this wizard. Select a file only to replace it."),
  LABEL_SNAPSHOT ("SNAPSHOT-Version",
                  "SNAPSHOT version"),
  HELP_SNAPSHOT ("Setzen Sie den Haken, um zu bestätigen, dass vorhandene Artefakte mit einer SNAPSHOT-Version ersetzt werden (nur für SNAPSHOT-Versionen erforderlich)",
                 "Tick to confirm that existing artefacts with a SNAPSHOT version are replaced (needed for SNAPSHOT versions only)"),
  BUTTON_CHECK ("Prüfen",
                "Check"),
  BUTTON_PUBLISH ("Veröffentlichen",
                  "Publish"),
  // Schematron form
  LABEL_MODE ("Modus",
              "Mode"),
  OPTION_MODE_FROM_FILE ("Nach der Datei: Schematron unverändert für .sch und .zip, XSLT unverändert für .xslt und .xsl",
                         "From the file: Schematron as is for .sch and .zip, XSLT as is for .xslt and .xsl"),
  HELP_MODE ("Was hochgeladen wird. Beim Transpilieren wird im Speicher aus dem Schematron ein XSLT erzeugt; nur dieses XSLT wird hochgeladen, nicht das Schematron.",
             "What is uploaded. Transpiling creates an XSLT from the Schematron in memory; only that XSLT is uploaded, not the Schematron."),
  LABEL_ENGINE ("Engine",
                "Engine"),
  HELP_ENGINE ("Die Engine des VES (Schematron unverändert) oder der Transpiler (Transpilieren). Wird für ein XSLT nicht verwendet. Standard: SchXslt2.",
               "The engine of the VES (Schematron as is) or the transpiler (transpile). Not used for an XSLT. Default: SchXslt2.");

  private final IMultilingualText m_aTP;

  EWizardText (@NonNull final String sDE, @NonNull final String sEN)
  {
    m_aTP = TextHelper.create_DE_EN (sDE, sEN);
  }

  @Nullable
  public String getDisplayText (@NonNull final Locale aContentLocale)
  {
    return DefaultTextResolver.getTextStatic (this, m_aTP, aContentLocale);
  }
}
