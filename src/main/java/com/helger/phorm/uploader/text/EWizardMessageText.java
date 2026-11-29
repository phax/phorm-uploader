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
 * Messages of the services of the publishing wizards (checks, results and prefill).<br>
 * Texts with arguments use the <code>MessageFormat</code> syntax, so single quotes must be doubled
 * (<code>''</code>) in these texts only.
 *
 * @author Philip Helger
 */
@Translatable
public enum EWizardMessageText implements IHasDisplayTextWithArgs
{
  // Coordinates
  VES_GROUP_ID_MISSING ("Die Gruppen-ID des VES fehlt",
                        "The group ID of the VES is missing"),
  VES_ARTIFACT_ID_MISSING ("Die Artefakt-ID des VES fehlt",
                           "The artifact ID of the VES is missing"),
  VES_VERSION_MISSING ("Die Version des VES fehlt",
                       "The version of the VES is missing"),
  VES_COORDINATE_INVALID ("Die Koordinate des VES ist ungültig: {0}",
                          "The coordinate of the VES is invalid: {0}"),
  RES_GROUP_ID_MISSING ("Die Gruppen-ID der Ressource fehlt",
                        "The group ID of the resource is missing"),
  RES_ARTIFACT_ID_MISSING ("Die Artefakt-ID der Ressource fehlt",
                           "The artifact ID of the resource is missing"),
  RES_VERSION_MISSING ("Die Version der Ressource fehlt",
                       "The version of the resource is missing"),
  RES_COORDINATE_INVALID ("Die Koordinate der Ressource ist ungültig: {0}",
                          "The coordinate of the resource is invalid: {0}"),
  // Base VES
  REQ_INVALID ("Das Basis-VES ''{0}'' ist ungültig - verwenden Sie groupID:artifactID:version ({1})",
               "The base VES ''{0}'' is invalid - use groupID:artifactID:version ({1})"),
  REQ_SELF ("Ein VES kann sich nicht selbst voraussetzen",
            "A VES cannot require itself"),
  REQ_IN_REPOSITORY ("Das Basis-VES ''{0}'' ist im Repository ''{1}'' enthalten",
                     "The base VES ''{0}'' is contained in the repository ''{1}''"),
  REQ_BUILT_IN ("Das Basis-VES ''{0}'' ist ein in phorm eingebauter Regelsatz",
                "The base VES ''{0}'' is a rule set built into phorm"),
  REQ_NOT_FOUND ("Das Basis-VES ''{0}'' existiert weder im Repository ''{1}'' noch als in phorm eingebauter Regelsatz",
                 "The base VES ''{0}'' exists neither in the repository ''{1}'' nor as a rule set built into phorm"),
  REQ_NOT_IN_REPOSITORY_NOT_CONFIGURED ("Das Basis-VES ''{0}'' existiert nicht im Repository ''{1}''. Die Verbindung zu phorm ist nicht konfiguriert, daher können die in phorm eingebauten Regelsätze nicht als Basis verwendet werden.",
                                        "The base VES ''{0}'' does not exist in the repository ''{1}''. The connection to phorm is not configured, so the rule sets built into phorm cannot be used as base."),
  REQ_NOT_IN_REPOSITORY_UNAVAILABLE ("Das Basis-VES ''{0}'' existiert nicht im Repository ''{1}''. Die in phorm eingebauten Regelsätze können derzeit nicht geprüft werden: {2}",
                                     "The base VES ''{0}'' does not exist in the repository ''{1}''. The rule sets built into phorm cannot be checked right now: {2}"),
  // VES data
  RELEASED_INVALID ("Das Veröffentlichungsdatum ''{0}'' ist ungültig - verwenden Sie das Format yyyy-MM-dd",
                    "The release date ''{0}'' is invalid - use the format yyyy-MM-dd"),
  SPDX_UNKNOWN ("Die SPDX-ID ''{0}'' der Lizenz ist in der SPDX-Liste Version {1} nicht enthalten",
                "The license SPDX ID ''{0}'' is not contained in the SPDX list version {1}"),
  // Commit
  COMMIT_CHECKS_FAILED ("Die Prüfungen sind fehlgeschlagen - es wurde nichts geschrieben",
                        "The checks failed - nothing was written"),
  COMMIT_OVERWRITE_UNCONFIRMED ("Ein vorhandenes SNAPSHOT-Artefakt würde überschrieben: bestätigen Sie dies - es wurde nichts geschrieben",
                                "An existing SNAPSHOT artefact would be overwritten: confirm that - nothing was written"),
  COMMIT_PREVIOUS_STEP_FAILED ("Ein vorheriger Schritt ist fehlgeschlagen",
                               "A previous step failed"),
  COMMIT_NOTHING_TO_DO ("Alles war bereits vorhanden - es wurde nichts geschrieben",
                        "Everything was already present - nothing was written"),
  COMMIT_PARTIAL ("Die Ressource wurde geschrieben, aber nicht alles. Starten Sie den Assistenten mit denselben Eingaben erneut, um den Vorgang abzuschließen",
                  "The resource was written but not everything. Run the wizard again with the same input to complete it"),
  STEP_FAILED ("{0}: {1}{2}", "{0}: {1}{2}"),
  COMMIT_NOTHING_WRITTEN ("Es wurde nichts geschrieben",
                          "Nothing was written"),
  COMMIT_DONE_XSD ("Das XSD und das VES sind im Repository",
                   "The XSD and the VES are in the repository"),
  COMMIT_DONE_SCHEMATRON ("Die Ressource und das VES sind im Repository",
                          "The resource and the VES are in the repository"),
  COMMIT_REFUSED ("{0} - es wurde nichts geschrieben",
                  "{0} - nothing was written"),
  UNEXPECTED_ERROR ("Es ist ein unerwarteter Fehler aufgetreten",
                    "An unexpected error occurred"),
  // Prefill
  PREFILL_COORDINATE_INVALID ("Die VES-Koordinate ist ungültig: {0}",
                              "The VES coordinate is invalid: {0}"),
  PREFILL_NO_VES ("Das Repository ''{0}'' enthält kein VES ''{1}''",
                  "The repository ''{0}'' contains no VES ''{1}''"),
  PREFILL_NOT_READ ("Das VES konnte nicht gelesen werden",
                    "The VES could not be read"),
  PREFILL_NOT_VALID ("Das VES ''{0}'' ist kein gültiges VES",
                     "The VES ''{0}'' is not a valid VES"),
  PREFILL_NO_XSD ("Das VES ''{0}'' enthält kein XSD - nur ein VES mit einem XML-Schema kann für diesen Assistenten verwendet werden",
                  "The VES ''{0}'' has no XSD - only a VES with an XML Schema can be used for this wizard"),
  PREFILL_SCHEMATRON_COUNT ("Das VES ''{0}'' hat {1} Schematron-Abschnitte - nur ein VES mit genau einem Schematron-Abschnitt kann für diesen Assistenten verwendet werden",
                            "The VES ''{0}'' has {1} Schematron sections - only a VES with exactly one Schematron section can be used for this wizard"),
  PREFILL_OTHER_GROUP ("Die Ressource des VES ''{0}'' liegt in einer anderen Gruppe - der Assistent benötigt das VES und die Ressource in derselben Gruppe",
                       "The resource of the VES ''{0}'' is in a different group - the wizard needs the VES and the resource in the same group"),
  // Plan (both wizards)
  REPOSITORY_NOT_WRITABLE ("Das Repository ''{0}'' ist nicht beschreibbar (siehe Seite ''Repositories'')",
                           "The repository ''{0}'' is not writable (see the page ''Repositories'')"),
  NAME_MISSING ("Der Name des VES fehlt",
                "The name of the VES is missing"),
  RES_ARTIFACT_SAME ("Die Artefakt-ID der Ressource muss sich von der Artefakt-ID des VES unterscheiden",
                     "The artifact ID of the resource must differ from the artifact ID of the VES"),
  NO_FILE_SELECTED ("Es wurde keine Datei ausgewählt",
                    "No file was selected"),
  FILE_EMPTY ("Die Datei ist leer",
              "The file is empty"),
  COORDINATE_CONFLICT ("''{0}'' ({1}) existiert bereits im Repository mit anderem Inhalt und kann nicht überschrieben werden: nur SNAPSHOT-Versionen dürfen überschrieben werden. Wählen Sie eine neue Version.",
                       "''{0}'' ({1}) already exists in the repository with different content and cannot be overwritten: only SNAPSHOT versions may be overwritten. Choose a new version."),
  VES_NOT_GENERATED ("Das VES konnte nicht erzeugt werden",
                     "The VES could not be generated"),
  GENERATED_VES_NOT_VALID ("Das erzeugte VES ist nicht gültig:",
                           "The generated VES is not valid:"),
  GENERATED_VES_NOT_CHECKED ("Das erzeugte VES konnte nicht geprüft werden",
                             "The generated VES could not be checked"),
  GENERATED_VES_NOT_CHECKED_EX ("Das erzeugte VES konnte nicht geprüft werden: {0}",
                                "The generated VES could not be checked: {0}"),
  ZIP_NOT_READ ("Die ZIP-Datei konnte nicht gelesen werden",
                "The ZIP could not be read"),
  // XSD wizard
  XSD_FILE_NOT_VALID ("Die Datei ist nicht gültig:",
                      "The file is not valid:"),
  XSD_FILE_NOT_CHECKED ("Die Datei konnte nicht geprüft werden",
                        "The file could not be checked"),
  XSD_MAIN_IGNORED ("Das Haupt-XML-Schema wird für ein einzelnes XSD ignoriert",
                    "The main XML Schema is ignored for a single XSD"),
  XSD_ZIP_NONE ("Die ZIP-Datei enthält kein XML-Schema (Dateiendung .xsd)",
                "The ZIP contains no XML Schema (file extension .xsd)"),
  XSD_ZIP_MANY ("Die ZIP-Datei enthält {0} XML-Schemas: wählen Sie das Haupt-XML-Schema aus, das die anderen einbindet oder importiert",
                "The ZIP contains {0} XML Schemas: select the main XML Schema, the one that includes or imports the others"),
  XSD_ZIP_ONE ("Die ZIP-Datei enthält genau ein XML-Schema, ''{0}'' wird als Haupt-XML-Schema verwendet",
               "The ZIP contains exactly one XML Schema, ''{0}'' is used as main XML Schema"),
  XSD_ZIP_NO_MAIN ("Die ZIP-Datei enthält das Haupt-XML-Schema ''{0}'' nicht",
                   "The ZIP does not contain the main XML Schema ''{0}''"),
  XSD_MAIN_WRONG_EXT ("Das Haupt-XML-Schema ''{0}'' muss die Dateiendung .xsd haben",
                      "The main XML Schema ''{0}'' must have the file extension .xsd"),
  XSD_ZIP_INFO ("Die ZIP-Datei hat {0} Einträge, entpackt {1} Bytes; alle Verweise der XML-Schemas werden innerhalb der ZIP-Datei aufgelöst",
                "The ZIP has {0} entries, {1} bytes unzipped; all references of the XML Schemas are resolved inside the ZIP"),
  XSD_FILE_EXT ("Die Dateiendung muss .xsd (ein einzelnes XML-Schema) oder .zip (XML-Schemas mit allen Dateien, die sie einbinden oder importieren) sein",
                "The file extension must be .xsd (a single XML Schema) or .zip (XML Schemas with all the files they include or import)"),
  XSD_REF_SINGLE ("Das XML-Schema verweist auf ''{0}'' (include, import, redefine oder override). phive löst Verweise für ein einzelnes XSD nicht auf - laden Sie stattdessen eine ZIP-Datei hoch, die alle XML-Schemas enthält",
                  "The XML Schema references ''{0}'' (include, import, redefine or override). phive does not resolve references for a single XSD - upload a ZIP that contains all XML Schemas instead"),
  XSD_NOT_READ ("Das XML-Schema konnte nicht gelesen werden",
                "The XML Schema could not be read"),
  XSD_ZIP_NO_ENTRY ("Die ZIP-Datei enthält keinen Eintrag ''{0}''",
                    "The ZIP contains no entry ''{0}''"),
  XSD_ZIP_ENTRY_NOT_READ ("Der ZIP-Eintrag ''{0}'' konnte nicht gelesen werden",
                          "The ZIP entry ''{0}'' could not be read"),
  XSD_ZIP_ENTRY_NOT_XML ("Der ZIP-Eintrag ''{0}'' ist kein wohlgeformtes XML",
                         "The ZIP entry ''{0}'' is not well-formed XML"),
  XSD_REF_OUTSIDE_ZIP ("Das XML-Schema ''{0}'' verweist auf ''{1}'' außerhalb der ZIP-Datei. Fügen Sie das XML-Schema der ZIP-Datei hinzu und verweisen Sie mit einem relativen Pfad darauf",
                       "The XML Schema ''{0}'' references ''{1}'' outside of the ZIP. Add the XML Schema to the ZIP and reference it by a relative path"),
  XSD_REF_NOT_IN_ZIP ("Das XML-Schema ''{0}'' verweist auf ''{1}'', das nicht in der ZIP-Datei enthalten ist",
                      "The XML Schema ''{0}'' references ''{1}'' which is not contained in the ZIP"),
  XSD_NOT_REFERENCED ("Das XML-Schema ''{0}'' in der ZIP-Datei wird vom Haupt-XML-Schema nicht referenziert",
                      "The XML Schema ''{0}'' in the ZIP is not referenced by the main XML Schema"),
  // Schematron wizard
  SCH_FILE_EXT ("Die Dateiendung muss .sch (ein Schematron), .zip (ein Schematron mit allen Dateien, die es einbindet) oder .xslt / .xsl (ein einzelnes XSLT) sein",
                "The file extension must be .sch (a Schematron), .zip (a Schematron with all the files it includes) or .xslt / .xsl (a single XSLT)"),
  SCH_XSLT_ONLY_IN_MODE_XSLT ("Eine XSLT-Datei kann nur im Modus „XSLT unverändert (eine einzelne Datei)“ hochgeladen werden",
                              "An XSLT file can only be uploaded in the mode 'XSLT as is (a single file)'"),
  SCH_MODE_XSLT_NEEDS_XSLT ("Der Modus „XSLT unverändert (eine einzelne Datei)“ benötigt eine XSLT-Datei (.xslt oder .xsl)",
                            "The mode 'XSLT as is (a single file)' needs an XSLT file (.xslt or .xsl)"),
  XSLT_NOT_VALID ("Das XSLT ist nicht gültig:",
                  "The XSLT is not valid:"),
  XSLT_NOT_CHECKED ("Das XSLT konnte nicht geprüft werden",
                    "The XSLT could not be checked"),
  RESOLVED_SCH_NOT_VALID ("Das aufgelöste Schematron ist nicht gültig:",
                          "The resolved Schematron is not valid:"),
  RESOLVED_SCH_NOT_CHECKED ("Das aufgelöste Schematron konnte nicht geprüft werden",
                            "The resolved Schematron could not be checked"),
  SCH_NOT_VALID ("Das Schematron ist nicht gültig:",
                 "The Schematron is not valid:"),
  SCH_NOT_CHECKED ("Das Schematron konnte nicht geprüft werden",
                   "The Schematron could not be checked"),
  CREATED_XSLT_NOT_VALID ("Das erzeugte XSLT ist nicht gültig:",
                          "The created XSLT is not valid:"),
  CREATED_XSLT_NOT_CHECKED ("Das erzeugte XSLT konnte nicht geprüft werden",
                            "The created XSLT could not be checked"),
  SCH_NOT_READ ("Das Schematron konnte nicht gelesen werden: {0}",
                "The Schematron could not be read: {0}"),
  SCH_INCLUDES ("Das Schematron bindet ''{0}'' ein. Ein einzelnes Schematron kann keine anderen Dateien einbinden - laden Sie stattdessen eine ZIP-Datei hoch, die das Schematron und alle Dateien enthält, die es einbindet",
                "The Schematron includes ''{0}''. A single Schematron cannot include other files - upload a ZIP that contains the Schematron and all the files it includes instead"),
  XSLT_MESSAGE ("XSLT: {0}",
                "XSLT: {0}"),
  XSLT_NOT_COMPILED ("Das XSLT konnte nicht kompiliert werden: {0}",
                     "The XSLT could not be compiled: {0}"),
  XSLT_USES_INCLUDE ("Das XSLT verwendet xsl:{0} von ''{1}''. Es wird nur eine einzelne XSLT-Datei ohne xsl:include oder xsl:import unterstützt",
                     "The XSLT uses xsl:{0} of ''{1}''. Only a single XSLT file is supported, without xsl:include or xsl:import"),
  XSLT_NOT_READ ("Das XSLT konnte nicht gelesen werden",
                 "The XSLT could not be read"),
  SCH_ZIP_NONE ("Die ZIP-Datei enthält kein Schematron (Dateiendung .sch)",
                "The ZIP contains no Schematron (file extension .sch)"),
  SCH_ZIP_ONE ("Die ZIP-Datei enthält genau ein Schematron, ''{0}'' wird als Haupt-Schematron verwendet",
               "The ZIP contains exactly one Schematron, ''{0}'' is used as main Schematron"),
  SCH_ZIP_MANY ("Die ZIP-Datei enthält {0} Schematrons: wählen Sie das Haupt-Schematron aus, das die anderen einbindet",
                "The ZIP contains {0} Schematrons: select the main Schematron, the one that includes the others"),
  SCH_ZIP_NO_MAIN ("Die ZIP-Datei enthält das Haupt-Schematron ''{0}'' nicht",
                   "The ZIP does not contain the main Schematron ''{0}''"),
  SCH_MAIN_WRONG_EXT ("Das Haupt-Schematron ''{0}'' muss die Dateiendung .sch haben",
                      "The main Schematron ''{0}'' must have the file extension .sch"),
  SCH_ZIP_NOT_RESOLVED ("Das Schematron der ZIP-Datei konnte nicht aufgelöst werden",
                        "The Schematron of the ZIP could not be resolved"),
  SCH_ZIP_INFO_RESOLVED ("Die ZIP-Datei hat {0} Einträge, entpackt {1} Bytes; die Includes und abstrakten Patterns von ''{2}'' wurden im Speicher zu einem Schematron aufgelöst. Die gespeicherte Datei ist daher nicht identisch mit der Hauptdatei der ZIP-Datei",
                         "The ZIP has {0} entries, {1} bytes unzipped; the includes and abstract patterns of ''{2}'' were resolved in memory into one Schematron. The stored file is therefore not identical to the main file of the ZIP"),
  CONVERSION_MESSAGE ("Konvertierung: {0}",
                      "Conversion: {0}"),
  CONVERSION_CAUSE ("Ursache: {0}",
                    "Cause: {0}"),
  SCH_CONVERTED ("Das Schematron wurde in ein XSLT mit {0} Bytes (SHA-256 {1}) umgewandelt, mit der Engine {2} von ph-schematron {3}",
                 "The Schematron was converted to an XSLT of {0} bytes (SHA-256 {1}) with the engine {2} of ph-schematron {3}"),
  SCH_NOT_CONVERTED ("Das Schematron konnte nicht in XSLT umgewandelt werden: {0}",
                     "The Schematron could not be converted to XSLT: {0}"),
  XSLT_KEPT ("Das XSLT im Repository wurde aus demselben Schematron mit derselben Engine und derselben Version von ph-schematron erzeugt. Die Namen innerhalb eines XSLT von SchXslt und SchXslt2 unterscheiden sich von Lauf zu Lauf, daher wird das XSLT des Repositorys beibehalten",
             "The XSLT in the repository was created from the same Schematron with the same engine and the same version of ph-schematron. The names inside an XSLT of SchXslt and SchXslt2 differ from run to run, so the XSLT of the repository is kept");

  private final IMultilingualText m_aTP;

  EWizardMessageText (@NonNull final String sDE, @NonNull final String sEN)
  {
    m_aTP = TextHelper.create_DE_EN (sDE, sEN);
  }

  @Nullable
  public String getDisplayText (@NonNull final Locale aContentLocale)
  {
    return DefaultTextResolver.getTextStatic (this, m_aTP, aContentLocale);
  }
}
