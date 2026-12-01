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
package com.helger.phorm.uploader.repo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.junit.jupiter.api.Test;

/**
 * Test class for class {@link ZipHelper}.
 *
 * @author Philip Helger
 */
public final class ZipHelperTest
{
  private static byte [] _zip (final String... aNames) throws IOException
  {
    final ByteArrayOutputStream aBAOS = new ByteArrayOutputStream ();
    try (final ZipOutputStream aZOS = new ZipOutputStream (aBAOS))
    {
      for (final String sName : aNames)
      {
        aZOS.putNextEntry (new ZipEntry (sName));
        aZOS.write (("content of " + sName).getBytes (StandardCharsets.UTF_8));
        aZOS.closeEntry ();
      }
    }
    return aBAOS.toByteArray ();
  }

  @Test
  public void testIsIgnoredZipEntry ()
  {
    assertTrue (ZipHelper.isIgnoredZipEntry ("__MACOSX/"));
    assertTrue (ZipHelper.isIgnoredZipEntry ("__MACOSX/a/._b.xsd"));
    assertTrue (ZipHelper.isIgnoredZipEntry ("/__MACOSX/._b.xsd"));
    assertTrue (ZipHelper.isIgnoredZipEntry ("__MACOSX\\._b.xsd"));
    assertTrue (ZipHelper.isIgnoredZipEntry ("__MACOSX"));
    assertFalse (ZipHelper.isIgnoredZipEntry ("__MACOSX2/b.xsd"));
    assertFalse (ZipHelper.isIgnoredZipEntry ("a/__MACOSX/b.xsd"));
    assertFalse (ZipHelper.isIgnoredZipEntry ("b.xsd"));
    assertFalse (ZipHelper.isIgnoredZipEntry (null));
  }

  @Test
  public void testCountIgnoredEntries () throws IOException
  {
    final byte [] aZip = _zip ("a.xsd", "__MACOSX/._a.xsd", "sub/b.xsd", "__MACOSX/sub/._b.xsd");
    assertEquals (2, ZipHelper.countIgnoredEntries (aZip));
    assertEquals (0, ZipHelper.countIgnoredEntries (_zip ("a.xsd", "sub/b.xsd")));
  }

  @Test
  public void testNotAZipHasNoIgnoredEntries ()
  {
    assertEquals (0, ZipHelper.countIgnoredEntries ("not a zip".getBytes (StandardCharsets.UTF_8)));
  }
}
