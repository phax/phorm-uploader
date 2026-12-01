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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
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

  private static List <String> _names (final byte [] aZip) throws IOException
  {
    final List <String> ret = new ArrayList <> ();
    try (final ZipInputStream aZIS = new ZipInputStream (new ByteArrayInputStream (aZip)))
    {
      ZipEntry aEntry;
      while ((aEntry = aZIS.getNextEntry ()) != null)
        ret.add (aEntry.getName ());
    }
    return ret;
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
  public void testWithoutIgnoredEntries () throws IOException
  {
    final byte [] aZip = _zip ("a.xsd", "__MACOSX/._a.xsd", "sub/b.xsd", "__MACOSX/sub/._b.xsd");
    final byte [] aCleaned = ZipHelper.withoutIgnoredEntries (aZip);
    assertEquals (List.of ("a.xsd", "sub/b.xsd"), _names (aCleaned));
    // The original is not changed
    assertEquals (4, _names (aZip).size ());
  }

  @Test
  public void testWithoutIgnoredEntriesIsDeterministic () throws IOException, InterruptedException
  {
    final byte [] aZip = _zip ("a.xsd", "__MACOSX/._a.xsd");
    final byte [] aFirst = ZipHelper.withoutIgnoredEntries (aZip);
    // The result must not depend on the time, otherwise the hash would change from check to publish
    Thread.sleep (2100);
    assertArrayEquals (aFirst, ZipHelper.withoutIgnoredEntries (aZip));
    assertEquals (1, ZipHelper.countIgnoredEntries (aZip));
    assertEquals (0, ZipHelper.countIgnoredEntries (aFirst));
  }

  @Test
  public void testWithoutIgnoredEntriesKeepsAZipWithoutMetadataAsIs () throws IOException
  {
    final byte [] aZip = _zip ("a.xsd", "sub/b.xsd");
    assertSame (aZip, ZipHelper.withoutIgnoredEntries (aZip));
  }

  @Test
  public void testNotAZipIsReturnedAsIs ()
  {
    final byte [] aBytes = "not a zip".getBytes (StandardCharsets.UTF_8);
    assertArrayEquals (aBytes, ZipHelper.withoutIgnoredEntries (aBytes));
  }
}
