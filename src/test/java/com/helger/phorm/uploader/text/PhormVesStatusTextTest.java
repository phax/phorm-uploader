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

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Locale;

import org.junit.jupiter.api.Test;

import com.helger.phorm.uploader.phorm.EPhormState;
import com.helger.phorm.uploader.repo.EVesStatusOperation;
import com.helger.phorm.uploader.repo.EVesStatusOutcome;
import com.helger.text.util.TextHelper;

/**
 * Test the English wording that is relied on by the log, the audit trail and the documentation, and
 * the German texts of the enums that show a text.
 *
 * @author Philip Helger
 */
public final class PhormVesStatusTextTest
{
  @Test
  public void testEnglishWordingIsKept ()
  {
    // Single quotes of texts without arguments stay single
    assertEquals ("The configuration property 'phorm.uploader.phorm.url' is not set",
                  LocalizedMessage.of (EPhormText.MSG_URL_NOT_SET).getEnglish ());
    // Single quotes of texts with arguments are doubled in the text
    assertEquals ("The VES 'com.example:order:1' does not exist in the repository 'upload-rules'",
                  LocalizedMessage.of (EVesStatusText.MSG_VES_NOT_FOUND, "com.example:order:1", "upload-rules")
                                  .getEnglish ());
    assertEquals ("The VES was marked as deprecated ('com.example:order:1')",
                  LocalizedMessage.of (EVesStatusText.MSG_DEPRECATE_CHANGED, "com.example:order:1").getEnglish ());
    assertEquals ("phorm reloaded its repositories: 1234 VES added, 2 removed",
                  LocalizedMessage.of (EPhormText.MSG_RELOAD_OK, Integer.toString (1234), Integer.toString (2))
                                  .getEnglish ());
    assertEquals ("The file has 1234 bytes but at most 10 bytes are allowed",
                  LocalizedMessage.of (ECommonText.FILE_TOO_LARGE, Integer.toString (1234), Integer.toString (10))
                                  .getEnglish ());
  }

  @Test
  public void testGermanText ()
  {
    assertEquals ("Das VES 'com.example:order:1' existiert nicht im Repository 'upload-rules'",
                  LocalizedMessage.of (EVesStatusText.MSG_VES_NOT_FOUND, "com.example:order:1", "upload-rules")
                                  .getText (TextHelper.DE));
    assertEquals ("phorm hat seine Repositories neu geladen: 1234 VES hinzugefügt, 2 entfernt",
                  LocalizedMessage.of (EPhormText.MSG_RELOAD_OK, Integer.toString (1234), Integer.toString (2))
                                  .getText (TextHelper.DE));
    assertEquals ("Die Datei hat keine Dateiendung, daher gibt es keine Prüfung dafür",
                  LocalizedMessage.of (ECommonText.FILE_NO_EXTENSION).getText (TextHelper.DE));
  }

  @Test
  public void testEnumsWithDisplayText ()
  {
    assertEquals ("Not configured", EPhormState.NOT_CONFIGURED.getDisplayText ());
    assertEquals ("Starting - rules are still loading", EPhormState.STARTING.getDisplayText (Locale.UK));
    assertEquals ("Startet - die Regeln werden noch geladen", EPhormState.STARTING.getDisplayText (TextHelper.DE));
    assertEquals ("Bereit", EPhormState.READY.getDisplayText (TextHelper.DE));

    assertEquals ("Add status file", EVesStatusOperation.ADD_STATUS.getDisplayText ());
    assertEquals ("Revert deprecation", EVesStatusOperation.REVERT_DEPRECATION.getDisplayText (Locale.UK));
    assertEquals ("Gültigkeitsdaten festlegen", EVesStatusOperation.VALIDITY.getDisplayText (TextHelper.DE));

    assertEquals ("SHA-256 mismatch", EVesStatusOutcome.HASH_MISMATCH.getDisplayText ());
    assertEquals ("Repository busy", EVesStatusOutcome.BUSY.getDisplayText (Locale.UK));
    assertEquals ("Nichts geändert", EVesStatusOutcome.UNCHANGED.getDisplayText (TextHelper.DE));
  }
}
