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
 * Texts of the page "Browse" and of the repository browser.<br>
 * Texts with arguments use the <code>MessageFormat</code> syntax, so single quotes must be doubled
 * (<code>''</code>) in these texts only.
 *
 * @author Philip Helger
 */
@Translatable
public enum EBrowseText implements IHasDisplayTextWithArgs
{
  PAGE_NAME ("Durchsuchen",
             "Browse"),
  TOP_LEVEL_GROUPS ("Gruppen der obersten Ebene:",
                    "Top level groups:"),
  GROUP_HEADING ("Gruppe {0}:",
                 "Group {0}:"),
  NOTHING_FOUND ("Nichts gefunden.",
                 "Nothing found."),
  GROUP ("Gruppe: ",
         "Group: "),
  ARTIFACT ("Artefakt: ",
            "Artifact: "),
  BACK_TO_TOP ("Zurück zur obersten Ebene",
               "Back to the top level"),
  VERSIONS_OF ("Versionen von {0} im Repository {1}:",
               "Versions of {0} in repository {1}:"),
  WARN_NO_VERSION ("Das Repository enthält keine Version von ''{0}''.",
                   "The repository contains no version of ''{0}''."),
  TH_COORDINATE ("Koordinate",
                 "Coordinate"),
  TH_PUBLISHED ("Veröffentlicht",
                "Published"),
  TH_KIND ("Art",
           "Kind"),
  TH_LATEST ("Neueste",
             "Latest"),
  KIND_SNAPSHOT ("SNAPSHOT (darf überschrieben werden)",
                 "SNAPSHOT (may be overwritten)"),
  KIND_RELEASE ("Release",
                "Release"),
  KIND_RELEASE_WORM ("Release (nur einmal beschreibbar)",
                     "Release (write once)"),
  LATEST ("neueste",
          "latest"),
  LATEST_RELEASE ("neuestes Release",
                  "latest release"),
  LINK_LOOK_UP ("Nachschlagen",
                "Look up"),
  ERR_INVALID_COORDINATE ("''{0}'' ist keine gültige Koordinate - erwartet wird ''groupID:artifactID:version[:classifier]'' mit einer statischen Version.",
                          "''{0}'' is not a valid coordinate - expected ''groupID:artifactID:version[:classifier]'' with a static version."),
  ERR_NO_EXTENSION ("Bitte geben Sie eine Dateiendung an, z. B. '.ves' oder '.xsd'.",
                    "Please provide a file extension, e.g. '.ves' or '.xsd'."),
  ROW_REPOSITORY ("Repository",
                  "Repository"),
  ROW_FILE_EXT ("Dateiendung",
                "File extension"),
  ROW_EXISTS ("Vorhanden",
              "Exists"),
  ROW_SHA256 ("SHA-256 (gespeichert)",
              "SHA-256 (stored)"),
  NOT_AVAILABLE ("nicht verfügbar",
                 "not available"),
  ROW_STATUS_FILE ("VES-Statusdatei",
                   "VES status file"),
  WARN_NO_REPOSITORY_BEFORE ("Es ist kein Repository verfügbar. Siehe die Seite ",
                            "No repository is available. See the page "),
  WARN_NO_REPOSITORY_AFTER (".",
                           "."),
  LABEL_REPOSITORY ("Repository",
                    "Repository"),
  LABEL_GROUP_ID ("Group-ID",
                  "Group ID"),
  LABEL_ARTIFACT_ID ("Artifact-ID",
                     "Artifact ID"),
  LABEL_COORDINATE ("Koordinate",
                    "Coordinate"),
  LABEL_FILE_EXT ("Dateiendung",
                  "File extension"),
  VERSIONS_INTRO ("Die Versionen eines Artefakts anzeigen (wie {0})",
                  "Show the versions of an artefact (like {0})"),
  BUTTON_SHOW_VERSIONS ("Versionen anzeigen",
                        "Show versions"),
  GROUPS_AS_OF ("{0} - Gruppen und Artefakte zum Zeitpunkt, zu dem das Repository gelesen wurde",
                "{0} - groups and artifacts as of the time the repository was read"),
  INFO_NO_TOC ("Das Repository ''{0}'' hat kein Gesamtinhaltsverzeichnis, daher können Gruppen und Artefakte nicht aufgelistet werden. Geben Sie stattdessen Group-ID und Artifact-ID ein.",
               "The repository ''{0}'' has no top-level table of contents, so groups and artifacts cannot be listed. Enter the group ID and artifact ID instead."),
  LOOKUP_INTRO ("Ein Artefakt nachschlagen: Existenz und gespeicherter Hashwert (wie {0})",
                "Look up an artefact: existence and stored hash (like {0})"),
  HELP_COORDINATE ("groupID:artifactID:version[:classifier]",
                   "groupID:artifactID:version[:classifier]"),
  BUTTON_LOOK_UP ("Nachschlagen",
                  "Look up"),
  ERR_NOT_AVAILABLE ("Das Repository ''{0}'' ist nicht verfügbar.",
                     "The repository ''{0}'' is not available."),
  ERR_READ_FAILED ("Das Lesen aus dem Repository ''{0}'' ist fehlgeschlagen.",
                   "Failed to read from the repository ''{0}''."),
  ERR_NO_TOC ("Das Repository ''{0}'' hat kein Gesamtinhaltsverzeichnis, daher können Gruppen und Artefakte nicht aufgelistet werden.",
              "The repository ''{0}'' has no top-level table of contents, so groups and artifacts cannot be listed.");

  private final IMultilingualText m_aTP;

  EBrowseText (@NonNull final String sDE, @NonNull final String sEN)
  {
    m_aTP = TextHelper.create_DE_EN (sDE, sEN);
  }

  @Nullable
  public String getDisplayText (@NonNull final Locale aContentLocale)
  {
    return DefaultTextResolver.getTextStatic (this, m_aTP, aContentLocale);
  }
}
