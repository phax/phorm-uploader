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
 * Texts of the phorm integration: connection state, reload and the phorm status page, in German and English. Texts with arguments must double single
 * quotes (rule of <code>MessageFormat</code>).
 *
 * @author Philip Helger
 */
@Translatable
public enum EPhormText implements IHasDisplayTextWithArgs
{
  STATE_NOT_CONFIGURED ("Nicht konfiguriert",
                        "Not configured"),
  STATE_UNREACHABLE ("Nicht erreichbar",
                     "Not reachable"),
  STATE_STARTING ("Startet - die Regeln werden noch geladen",
                  "Starting - rules are still loading"),
  STATE_READY ("Bereit",
               "Ready"),
  STATE_ERROR ("Fehler",
               "Error"),
  MSG_NOT_CONNECTED ("Die Verbindung zu phorm ist nicht konfiguriert",
                     "The connection to phorm is not configured"),
  MSG_VESIDS_NOT_READ ("Die Liste der VESIDs konnte nicht von phorm gelesen werden: {0}",
                       "The list of VESIDs could not be read from phorm: {0}"),
  MSG_URL_NOT_SET ("Die Konfigurationseigenschaft 'phorm.uploader.phorm.url' ist nicht gesetzt",
                   "The configuration property 'phorm.uploader.phorm.url' is not set"),
  MSG_READY ("phorm ist bereit",
             "phorm is ready"),
  MSG_STARTING ("phorm läuft, ist aber noch nicht bereit - es lädt seine Regeln nach dem Start im Hintergrund",
                "phorm is running but not ready yet - it loads its rules in the background after the start"),
  MSG_READINESS_FAILED ("Die Bereitschaftsprüfung ist fehlgeschlagen: {0}",
                        "The readiness check failed: {0}"),
  MSG_UNREACHABLE ("phorm unter ''{0}'' ist nicht erreichbar: {1}",
                   "phorm at ''{0}'' cannot be reached: {1}"),
  MSG_REPOS_NOT_READ ("Die Repositories konnten nicht von phorm gelesen werden: {0}",
                      "The repositories could not be read from phorm: {0}"),
  MSG_ADMIN_TOKEN_MISSING ("Das Admin-Token ('phorm.uploader.phorm.admin-token') ist nicht konfiguriert",
                           "The admin token ('phorm.uploader.phorm.admin-token') is not configured"),
  MSG_NO_READINESS_ANSWER ("phorm unter ''{0}'' hat die Bereitschaftsprüfung nicht beantwortet: {1}",
                           "phorm at ''{0}'' did not answer the readiness check: {1}"),
  MSG_RELOAD_NO_ADMIN_TOKEN ("Das Admin-Token ('phorm.uploader.phorm.admin-token') ist nicht konfiguriert - phorm kann nicht neu geladen werden",
                             "The admin token ('phorm.uploader.phorm.admin-token') is not configured - phorm cannot be reloaded"),
  MSG_RELOAD_OK ("phorm hat seine Repositories neu geladen: {0} VES hinzugefügt, {1} entfernt",
                 "phorm reloaded its repositories: {0} VES added, {1} removed"),
  MSG_RELOAD_REFUSED ("phorm hat das Neuladen abgelehnt oder es ist fehlgeschlagen; phorm behält seinen bisherigen Zustand",
                      "phorm refused or failed the reload and keeps its previous state"),
  MSG_RELOAD_ERROR ("phorm konnte nicht neu geladen werden: {0}",
                    "phorm could not be reloaded: {0}"),
  RELOAD_ADDED ("Hinzugefügte VESIDs:",
                "Added VESIDs:"),
  RELOAD_REMOVED ("Entfernte VESIDs:",
                  "Removed VESIDs:"),
  RELOAD_REPORTED ("Von phorm gemeldet:",
                   "Reported by phorm:"),
  RELOAD_INFO_NOT_CONFIGURED ("phorm sieht die Änderung erst, nachdem es seine Repositories neu geladen hat. Die Verbindung zu phorm ist in dieser Anwendung nicht konfiguriert ('phorm.uploader.phorm.url'); phorm muss daher dort neu geladen werden.",
                              "phorm only sees the change after it reloaded its repositories. The connection to phorm is not configured in this application ('phorm.uploader.phorm.url'), so it has to be reloaded there."),
  RELOAD_INFO_NO_ADMIN_TOKEN ("phorm sieht die Änderung erst, nachdem es seine Repositories neu geladen hat. Das Admin-Token ('phorm.uploader.phorm.admin-token') ist nicht konfiguriert; diese Anwendung kann phorm daher nicht neu laden.",
                              "phorm only sees the change after it reloaded its repositories. The admin token ('phorm.uploader.phorm.admin-token') is not configured, so this application cannot reload phorm."),
  RELOAD_INFO_NOT_BACKED ("Das Repository ''{0}'' ist nicht als von phorm gelesen konfiguriert (''phorm.uploader.phorm.repositories''); phorm wird daher nicht automatisch neu geladen.",
                          "The repository ''{0}'' is not configured as read by phorm (''phorm.uploader.phorm.repositories''), so phorm is not reloaded automatically."),
  RELOAD_INFO_ASK_PUBLISHER ("phorm sieht die Änderung erst, nachdem es seine Repositories neu geladen hat. Bitten Sie einen Benutzer mit der Rolle 'publisher', phorm neu zu laden.",
                             "phorm only sees the change after it reloaded its repositories. Ask a user with the role 'publisher' to reload phorm."),
  RELOAD_INFO_NEEDED ("phorm sieht die Änderung erst, nachdem es seine Repositories neu geladen hat.",
                      "phorm only sees the change after it reloaded its repositories."),
  BUTTON_RELOAD_NOW ("phorm jetzt neu laden",
                     "Reload phorm now"),
  PAGE_NAME ("phorm-Status",
             "phorm status"),
  ERR_ROLE_PUBLISHER ("Sie benötigen die Rolle 'publisher', um phorm neu zu laden.",
                      "You need the role 'publisher' to reload phorm."),
  TH_PROPERTY ("Eigenschaft",
               "Property"),
  TH_VALUE ("Wert",
            "Value"),
  ROW_URL ("phorm-URL",
           "phorm URL"),
  ROW_VERSION ("phorm-Version",
               "phorm version"),
  ROW_VESIDS ("VESIDs (einschließlich veralteter)",
              "VESIDs (including deprecated)"),
  ROW_ADMIN_API ("Admin-API",
                 "Admin API"),
  ROW_RELOAD_MODE ("Neuladen nach einem Commit",
                   "Reload after a commit"),
  ROW_CHECKED_AT ("Geprüft am",
                  "Checked at"),
  VAL_UNKNOWN ("unbekannt",
               "unknown"),
  VAL_CONFIGURED ("konfiguriert",
                  "configured"),
  VAL_NOT_CONFIGURED ("nicht konfiguriert",
                      "not configured"),
  VAL_AUTOMATIC ("automatisch",
                 "automatic"),
  VAL_MANUAL ("manuell",
              "manual"),
  REPOS_TITLE ("Repositories aus Sicht von phorm:",
               "Repositories as phorm sees them:"),
  REPOS_NONE ("phorm hat kein externes Repository geladen.",
              "phorm has loaded no external repository."),
  TH_ID ("ID",
         "ID"),
  TH_VES ("VES",
          "VES"),
  NOT_AVAILABLE ("Nicht verfügbar",
                 "Not available"),
  LAST_RELOAD ("Letztes Neuladen durch diese Anwendung ({0}):",
               "Last reload by this application ({0}):"),
  LAST_RELOAD_USER ("Letztes Neuladen durch diese Anwendung ({0}, Benutzer {1}):",
                    "Last reload by this application ({0}, user {1}):"),
  BUTTON_RELOAD ("phorm neu laden",
                 "Reload phorm"),
  RELOAD_ATOMIC ("phorm wechselt atomar zu den neu geladenen Regeln; bei einem Fehler behält es seinen bisherigen Zustand.",
                 "phorm swaps to the newly loaded rules atomically; on any error it keeps its previous state."),
  INFO_CANNOT_RELOAD ("phorm kann von hier aus nicht neu geladen werden: Setzen Sie {0} (passend zu phorm.api.admin.token auf der phorm-Seite).",
                      "phorm cannot be reloaded from here: set {0} (matching phorm.api.admin.token on the phorm side)."),
  INFO_SET_URL ("Setzen Sie die Konfigurationseigenschaft {0}, um den Uploader mit phorm zu verbinden.",
                "Set the configuration property {0} to connect the uploader to phorm.");

  private final IMultilingualText m_aTP;

  EPhormText (@NonNull final String sDE, @NonNull final String sEN)
  {
    m_aTP = TextHelper.create_DE_EN (sDE, sEN);
  }

  @Nullable
  public String getDisplayText (@NonNull final Locale aContentLocale)
  {
    return DefaultTextResolver.getTextStatic (this, m_aTP, aContentLocale);
  }
}
