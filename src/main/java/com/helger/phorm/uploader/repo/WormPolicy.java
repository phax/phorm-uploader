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

import java.util.Locale;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.concurrent.Immutable;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.string.StringHelper;
import com.helger.diver.api.coord.DVRCoordinate;

/**
 * The WORM (write once, read many) policy of the archive, see the wiki page ADR 0003:
 * <ul>
 * <li>Nothing is ever deleted.</li>
 * <li>An existing artefact may only be overwritten if the <b>version</b> of its coordinate has the
 * qualifier <code>SNAPSHOT</code> (the check of ph-diver is case insensitive). This is not the
 * optional fourth part of a coordinate.</li>
 * <li>Files with the extension <code>.status</code> are exempt, because they are mutable by
 * definition.</li>
 * </ul>
 * The overwrite flag of the ph-scuba uploader is always derived from this policy and never offered
 * as a choice to the user.
 *
 * @author Philip Helger
 */
@Immutable
public final class WormPolicy
{
  /** The file extension of the VES status files, including the leading dot */
  public static final String FILE_EXT_STATUS = ".status";

  private WormPolicy ()
  {}

  /**
   * @return <code>false</code> always: no code path of the uploader deletes anything.
   */
  public static boolean isDeleteAllowed ()
  {
    return false;
  }

  /**
   * @param sFileExt
   *        The file extension with or without the leading dot. May be <code>null</code>.
   * @return <code>true</code> if the file extension denotes a VES status file (case insensitive).
   */
  public static boolean isStatusFile (@Nullable final String sFileExt)
  {
    if (StringHelper.isEmpty (sFileExt))
      return false;
    final String sRealExt = sFileExt.startsWith (".") ? sFileExt : "." + sFileExt;
    return FILE_EXT_STATUS.equals (sRealExt.toLowerCase (Locale.ROOT));
  }

  /**
   * @param aCoordinate
   *        The coordinate to check. May not be <code>null</code>.
   * @return <code>true</code> if the version of the coordinate is a static version with the
   *         qualifier <code>SNAPSHOT</code>. A pseudo version never is.
   */
  public static boolean isSnapshot (@NonNull final DVRCoordinate aCoordinate)
  {
    ValueEnforcer.notNull (aCoordinate, "Coordinate");
    return aCoordinate.getVersionObj ().isStaticSnapshotVersion ();
  }

  /**
   * Check if an artefact that already exists may be replaced.
   *
   * @param aCoordinate
   *        The coordinate of the artefact. May not be <code>null</code>.
   * @param sFileExt
   *        The file extension of the artefact with or without the leading dot. May be
   *        <code>null</code>.
   * @return <code>true</code> if the artefact may be overwritten: it is a SNAPSHOT version or a
   *         status file.
   */
  public static boolean isOverwriteAllowed (@NonNull final DVRCoordinate aCoordinate,
                                            @Nullable final String sFileExt)
  {
    return isStatusFile (sFileExt) || isSnapshot (aCoordinate);
  }
}
