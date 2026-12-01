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
import java.io.IOException;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.Nonnegative;
import com.helger.annotation.concurrent.Immutable;

/**
 * Helper for the ZIP files of the wizards. A ZIP that was created on macOS contains the folder
 * <code>__MACOSX/</code> with resource forks that have the name and the file extension of the real
 * files (<code>__MACOSX/._a.xsd</code>) but only contain metadata. They must be ignored. The check of
 * ph-scuba skips this folder, this class does the same where the application looks for files.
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
}
