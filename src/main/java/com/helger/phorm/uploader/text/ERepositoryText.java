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
 * Texts of the page "Repositories" and of the repository configuration, the probe and the access.<br>
 * Texts with arguments use the <code>MessageFormat</code> syntax, so single quotes must be doubled
 * (<code>''</code>) in these texts only.
 *
 * @author Philip Helger
 */
@Translatable
public enum ERepositoryText implements IHasDisplayTextWithArgs
{
  PAGE_NAME ("Repositories",
             "Repositories"),
  ACCESS_UNKNOWN ("Nicht geprüft",
                  "Not verified"),
  ERR_ONLY_ADMIN ("Nur Administratoren können die Repository-Konfiguration neu laden.",
                  "Only administrators can reload the repository configuration."),
  OK_RELOADED ("Die Repository-Konfiguration wurde neu geladen: {0} Repositories.",
               "The repository configuration was reloaded: {0} repositories."),
  WARN_RELOADED ("Die Repository-Konfiguration wurde neu geladen, aber nicht alles ist verfügbar: {0} von {1} Repositories sind geöffnet.",
                 "The repository configuration was reloaded but not everything is available: {0} of {1} repositories are open."),
  ERR_PROBE_UNKNOWN ("Das zu testende Repository existiert nicht.",
                     "The repository to probe does not exist."),
  PROBE_RESULT ("Test des Repositorys ''{0}'': {1}",
                "Probe of repository ''{0}'': {1}"),
  WARN_NOT_CONFIGURED ("Es ist kein Repository konfiguriert. Setzen Sie die Konfigurationseigenschaft {0} auf den Pfad einer ph-diver-Repository-Konfigurationsdatei.",
                       "No repository configured. Set the configuration property {0} to the path of a ph-diver repository configuration file."),
  CONFIG_FILE ("Repository-Konfigurationsdatei: {0}",
               "Repository configuration file: {0}"),
  ERR_CONFIG_UNREADABLE ("Die Repository-Konfiguration konnte nicht gelesen werden.",
                         "The repository configuration could not be read."),
  WARN_NO_REPOSITORIES ("Die Repository-Konfigurationsdatei enthält kein Repository.",
                        "The repository configuration file contains no repository."),
  TH_ID ("ID",
         "ID"),
  TH_TYPE ("Typ",
           "Type"),
  TH_LOCATION ("Ort",
               "Location"),
  TH_READABLE ("Lesbar",
               "Readable"),
  TH_WRITABLE ("Beschreibbar",
               "Writable"),
  TH_MESSAGES ("Meldungen",
               "Messages"),
  PROBED (" (getestet)",
          " (probed)"),
  BUTTON_PROBE ("Testen",
                "Probe"),
  READ_ONLY (" (schreibgeschützt)",
             " (read-only)"),
  NOT_AVAILABLE ("Nicht verfügbar:",
                 "Not available:"),
  PROBE_LINE ("Test: {0}",
              "Probe: {0}"),
  READ_AT ("Gelesen um {0}",
           "Read at {0}"),
  BUTTON_RELOAD ("Repository-Konfiguration neu laden",
                 "Reload the repository configuration"),
  PROBE_NOT_OPEN ("Das Repository konnte nicht geöffnet werden.",
                  "The repository could not be opened."),
  PROBE_NO_TOC ("Kann nicht getestet werden: Das Repository hat kein Gesamtinhaltsverzeichnis (toptoc), das geprüft werden könnte.",
                "Cannot be probed: the repository has no top-level table of contents (toptoc) that could be checked."),
  PROBE_OK ("Das Gesamtinhaltsverzeichnis wurde gelesen.",
            "The top-level table of contents was read."),
  PROBE_UNREACHABLE ("Das Gesamtinhaltsverzeichnis konnte nicht gelesen werden: Das Repository ist nicht erreichbar, der Zugriff wird verweigert oder die Datei existiert nicht.",
                     "The top-level table of contents could not be read: the repository is not reachable, access is denied or the file does not exist."),
  PROBE_TIMEOUT ("Das Repository hat nicht innerhalb von {0} ms geantwortet.",
                 "The repository did not answer within {0} ms."),
  PROBE_INTERRUPTED ("Der Test wurde unterbrochen.",
                     "The probe was interrupted."),
  PROBE_FAILED ("Der Test ist fehlgeschlagen.",
                "The probe failed."),
  ERR_BASE_DIR_MISSING ("Das Basisverzeichnis ''{0}'' existiert nicht. Der Uploader legt keine Repositories an.",
                        "The base directory ''{0}'' does not exist. The uploader does not create repositories."),
  ERR_OPEN_FAILED ("Das Repository konnte nicht geöffnet werden: {0}",
                   "Failed to open the repository: {0}"),
  ERR_NOT_OPENED ("Das Repository konnte nicht geöffnet werden",
                  "The repository could not be opened"),
  WARN_DIR_NOT_WRITABLE ("Das Repository ist als beschreibbar konfiguriert, aber das Verzeichnis ist nicht beschreibbar",
                         "The repository is configured as writable but the directory is not writable"),
  ERR_CONFIG_FILE_MISSING ("Die Repository-Konfigurationsdatei ''{0}'' existiert nicht",
                           "The repository configuration file ''{0}'' does not exist"),
  ERR_CONFIG_READ_FAILED ("Die Repository-Konfigurationsdatei konnte nicht gelesen werden: {0}",
                          "Failed to read the repository configuration file: {0}"),
  ERR_CONFIG_FILE_READ_FAILED ("Die Repository-Konfigurationsdatei ''{0}'' konnte nicht gelesen werden",
                               "Failed to read the repository configuration file ''{0}''"),
  ERR_NO_SUCH_REPOSITORY ("Es gibt kein Repository mit der ID ''{0}''",
                          "There is no repository with the ID ''{0}''"),
  ERR_REPOSITORY_NOT_OPEN ("Das Repository ''{0}'' konnte nicht geöffnet werden",
                           "The repository ''{0}'' could not be opened"),
  ERR_REPOSITORY_BUSY ("Das Repository ''{0}'' wird gerade von jemand anderem beschrieben",
                       "The repository ''{0}'' is currently written by someone else");

  private final IMultilingualText m_aTP;

  ERepositoryText (@NonNull final String sDE, @NonNull final String sEN)
  {
    m_aTP = TextHelper.create_DE_EN (sDE, sEN);
  }

  @Nullable
  public String getDisplayText (@NonNull final Locale aContentLocale)
  {
    return DefaultTextResolver.getTextStatic (this, m_aTP, aContentLocale);
  }
}
