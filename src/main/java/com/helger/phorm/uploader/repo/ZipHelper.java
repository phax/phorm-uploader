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

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.Nonnegative;
import com.helger.annotation.concurrent.Immutable;

/**
 * Helper for the ZIP files of the wizards. A ZIP that was created on macOS contains the folder
 * <code>__MACOSX/</code> with resource forks that have the name and the file extension of the real
 * files (<code>__MACOSX/._a.xsd</code>) but only contain metadata. They must be ignored.
 *
 * @author Philip Helger
 */
@Immutable
public final class ZipHelper
{
  /** The folder that macOS adds to a ZIP */
  public static final String MACOSX_FOLDER = "__MACOSX";

  private ZipHelper ()
  {}

  /**
   * Check if a ZIP entry must be ignored when looking for files in a ZIP, because it is part of
   * the folder <code>__MACOSX/</code> in the root of the ZIP.
   *
   * @param sPath
   *        The path of the ZIP entry, with or without a leading slash. May be <code>null</code>.
   * @return <code>true</code> if the entry is to be ignored.
   */
  public static boolean isIgnoredZipEntry (@Nullable final String sPath)
  {
    if (sPath == null)
      return false;
    String sRelative = sPath.replace ('\\', '/');
    if (sRelative.startsWith ("/"))
      sRelative = sRelative.substring (1);
    return sRelative.equals (MACOSX_FOLDER) || sRelative.startsWith (MACOSX_FOLDER + "/");
  }

  /** The time of an entry that has none, so that the same input always gives the same ZIP */
  private static final long FIXED_TIME = 1_767_225_600_000L;

  /**
   * Count the entries of a ZIP that are ignored (see {@link #isIgnoredZipEntry(String)}).
   *
   * @param aZip
   *        The content of the ZIP. May not be <code>null</code>.
   * @return The number of ignored entries, 0 if there are none or if it cannot be read as ZIP.
   */
  @Nonnegative
  public static int countIgnoredEntries (@NonNull final byte [] aZip)
  {
    int ret = 0;
    try (final ZipInputStream aZIS = new ZipInputStream (new ByteArrayInputStream (aZip)))
    {
      ZipEntry aEntry;
      while ((aEntry = aZIS.getNextEntry ()) != null)
        if (isIgnoredZipEntry (aEntry.getName ()))
          ++ret;
    }
    catch (final IOException | RuntimeException ex)
    {
      // Let the check report the problem
      return 0;
    }
    return ret;
  }

  /**
   * Get a copy of a ZIP without the entries that are ignored (see
   * {@link #isIgnoredZipEntry(String)}). The other entries keep their name, content and time, so
   * the same ZIP always gives the same result.
   *
   * @param aZip
   *        The content of the ZIP. May not be <code>null</code>.
   * @return The passed array itself if there is nothing to ignore (or if it cannot be read as ZIP,
   *         so that the checks report the real problem), otherwise a new ZIP.
   */
  @NonNull
  public static byte [] withoutIgnoredEntries (@NonNull final byte [] aZip)
  {
    if (countIgnoredEntries (aZip) == 0)
      return aZip;

    try (final ZipInputStream aZIS = new ZipInputStream (new ByteArrayInputStream (aZip)))
    {
      final ByteArrayOutputStream aBAOS = new ByteArrayOutputStream ();
      try (final ZipOutputStream aZOS = new ZipOutputStream (aBAOS))
      {
        ZipEntry aEntry;
        while ((aEntry = aZIS.getNextEntry ()) != null)
          if (!isIgnoredZipEntry (aEntry.getName ()))
          {
            final ZipEntry aNew = new ZipEntry (aEntry.getName ());
            aNew.setTime (aEntry.getTime () >= 0 ? aEntry.getTime () : FIXED_TIME);
            aZOS.putNextEntry (aNew);
            aZIS.transferTo (aZOS);
            aZOS.closeEntry ();
          }
      }
      return aBAOS.toByteArray ();
    }
    catch (final IOException | RuntimeException ex)
    {
      // Let the check report the problem
      return aZip;
    }
  }
}
