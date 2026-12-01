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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

import com.helger.text.display.IHasDisplayTextWithArgs;
import com.helger.text.util.TextHelper;

/**
 * Checks all text enums of the package: German and English text are present, they use the same
 * placeholders and the placeholders survive the formatting (a single quote that is not doubled
 * swallows them).
 *
 * @author Philip Helger
 */
public final class TextEnumsTest
{
  private static final Pattern PLACEHOLDER = Pattern.compile ("\\{(\\d+)\\}");

  private static List <Class <?>> _getAllTextEnums () throws Exception
  {
    final List <Class <?>> ret = new ArrayList <> ();
    final File aDir;
    try
    {
      aDir = new File (ECommonText.class.getProtectionDomain ().getCodeSource ().getLocation ().toURI ()).toPath ()
                                                                                                         .resolve (ECommonText.class.getPackageName ()
                                                                                                                                    .replace ('.',
                                                                                                                                              '/'))
                                                                                                         .toFile ();
    }
    catch (final URISyntaxException ex)
    {
      throw new IllegalStateException (ex);
    }
    for (final String sName : aDir.list ())
      if (sName.matches ("E[A-Za-z0-9]+Text\\.class"))
      {
        final Class <?> aClass = Class.forName (ECommonText.class.getPackageName () +
                                                "." +
                                                sName.substring (0, sName.length () - ".class".length ()));
        if (aClass.isEnum () && IHasDisplayTextWithArgs.class.isAssignableFrom (aClass))
          ret.add (aClass);
      }
    return ret;
  }

  private static TreeSet <String> _getPlaceholders (final String sText)
  {
    final TreeSet <String> ret = new TreeSet <> ();
    final Matcher aMatcher = PLACEHOLDER.matcher (sText);
    while (aMatcher.find ())
      ret.add (aMatcher.group (1));
    return ret;
  }

  @Test
  public void testAllTextEnums () throws Exception
  {
    final List <Class <?>> aEnums = _getAllTextEnums ();
    assertTrue (aEnums.size () >= 2, "Found " + aEnums);
    for (final Class <?> aClass : aEnums)
      for (final Object aConstant : aClass.getEnumConstants ())
      {
        final IHasDisplayTextWithArgs aText = (IHasDisplayTextWithArgs) aConstant;
        final String sWhat = aClass.getSimpleName () + "." + aConstant;
        final String sDE = aText.getDisplayText (TextHelper.DE);
        final String sEN = aText.getDisplayText (TextHelper.EN);
        assertNotNull (sDE, sWhat + " has no German text");
        assertNotNull (sEN, sWhat + " has no English text");
        assertFalse (sDE.isBlank (), sWhat + " has an empty German text");
        assertFalse (sEN.isBlank (), sWhat + " has an empty English text");

        final TreeSet <String> aPlaceholdersDE = _getPlaceholders (sDE);
        assertEquals (_getPlaceholders (sEN),
                      aPlaceholdersDE,
                      sWhat + ": different placeholders in German and English");

        if (!aPlaceholdersDE.isEmpty ())
        {
          final Object [] aArgs = new Object [10];
          for (int i = 0; i < aArgs.length; ++i)
            aArgs[i] = "ARG" + i;
          for (final Locale aLocale : new Locale [] { TextHelper.DE, TextHelper.EN, Locale.UK })
          {
            final String sFormatted = aText.getDisplayTextWithArgs (aLocale, aArgs);
            for (final String sIndex : aPlaceholdersDE)
              assertTrue (sFormatted.contains ("ARG" + sIndex),
                          sWhat +
                                                                " in " +
                                                                aLocale +
                                                                ": the placeholder {" +
                                                                sIndex +
                                                                "} is lost (single quote not doubled?): " +
                                                                sFormatted);
            assertFalse (sFormatted.contains ("{"), sWhat + ": not resolved: " + sFormatted);
          }
        }
      }
  }

  @Test
  public void testLocalizedMessage ()
  {
    final LocalizedMessage aMsg = LocalizedMessage.of (ECommonText.FILE_TOO_LARGE,
                                                       Long.toString (1234567L),
                                                       Integer.toString (10));
    assertEquals ("The file has 1234567 bytes but at most 10 bytes are allowed", aMsg.getEnglish ());
    assertEquals (aMsg.getEnglish (), aMsg.toString ());
    assertEquals ("Die Datei hat 1234567 Bytes, erlaubt sind höchstens 10 Bytes", aMsg.getText (TextHelper.DE));
    assertEquals ("The file has 1234567 bytes but at most 10 bytes are allowed", aMsg.getText (Locale.UK));

    // No boxed numbers: use Integer.toString and the like
    assertThrows (IllegalArgumentException.class,
                  () -> LocalizedMessage.of (ECommonText.FILE_TOO_LARGE, Integer.valueOf (1), Integer.toString (2)));

    // A message as an argument is resolved in the locale of the outer text
    final LocalizedMessage aOuter = LocalizedMessage.of (com.helger.phorm.uploader.text.EWizardMessageText.STEP_FAILED,
                                                         LocalizedMessage.of (ECommonText.YES),
                                                         LocalizedMessage.of (ECommonText.NO),
                                                         "!");
    assertEquals ("Yes: No!", aOuter.getEnglish ());
    assertEquals ("Ja: Nein!", aOuter.getText (TextHelper.DE));

    final LocalizedMessage aPlain = LocalizedMessage.plain ("Something 'quoted' {0}");
    assertEquals ("Something 'quoted' {0}", aPlain.getText (TextHelper.DE));
    assertEquals ("", LocalizedMessage.plain (null).getEnglish ());
  }
}
