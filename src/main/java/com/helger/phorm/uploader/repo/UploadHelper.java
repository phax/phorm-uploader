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

import java.security.MessageDigest;
import java.util.Locale;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.concurrent.Immutable;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.string.StringHelper;
import com.helger.base.string.StringHex;
import com.helger.diver.api.DVRException;
import com.helger.diver.api.coord.DVRCoordinate;
import com.helger.io.file.FilenameHelper;
import com.helger.phorm.uploader.text.EUploadText;
import com.helger.phorm.uploader.text.LocalizedMessage;
import com.helger.security.messagedigest.EMessageDigestAlgorithm;

/**
 * Helper methods shared by the upload and the validation of files. They mirror the helpers of the
 * ph-scuba CLI.
 *
 * @author Philip Helger
 */
@Immutable
public final class UploadHelper
{
  private UploadHelper ()
  {}

  /**
   * Get the file extension of a file name, as used in the repository key and to select the content
   * check.
   *
   * @param sFileName
   *        The file name, may contain a path. May be <code>null</code>.
   * @return The file extension in lower case including the leading dot or <code>null</code> if the
   *         file name has no extension. The extension is lower case, because the content checks
   *         are selected case insensitive and a VES refers to its resources with lower case
   *         extensions.
   */
  @Nullable
  public static String getFileExt (@Nullable final String sFileName)
  {
    if (StringHelper.isEmpty (sFileName))
      return null;
    final String sExt = FilenameHelper.getExtension (FilenameHelper.getWithoutPath (sFileName));
    return StringHelper.isEmpty (sExt) ? null : "." + sExt.toLowerCase (Locale.ROOT);
  }

  /**
   * Calculate the SHA-256 hash value.
   *
   * @param aContent
   *        The content. May not be <code>null</code>.
   * @return The lower case hex encoded hash value. Never <code>null</code>.
   */
  @NonNull
  public static String getSha256Hex (@NonNull final byte [] aContent)
  {
    ValueEnforcer.notNull (aContent, "Content");
    final MessageDigest aMD = EMessageDigestAlgorithm.SHA_256.createMessageDigest ();
    aMD.update (aContent);
    return StringHex.getHexEncoded (aMD.digest ());
  }

  /**
   * Check a hash value as the CLI does: the expected value may be provided in upper case.
   *
   * @param sActualSha256
   *        The actual lower case hex encoded hash value. May not be <code>null</code>.
   * @param sExpectedSha256
   *        The expected hash value. May be <code>null</code>.
   * @return <code>true</code> if no value is expected or if it matches.
   */
  public static boolean isSha256Matching (@NonNull final String sActualSha256, @Nullable final String sExpectedSha256)
  {
    if (StringHelper.isEmpty (sExpectedSha256) || sExpectedSha256.isBlank ())
      return true;
    return sActualSha256.equals (sExpectedSha256.trim ().toLowerCase (Locale.ROOT));
  }

  /**
   * Parse a coordinate with a static version, as needed to write to a repository.
   *
   * @param sCoordinate
   *        The coordinate in the form <code>groupID:artifactID:version[:classifier]</code>. May be
   *        <code>null</code>.
   * @return The parsed coordinate. Never <code>null</code>.
   * @throws IllegalArgumentException
   *         (a {@link LocalizedIllegalArgumentException}) with a message that can be shown to the user, if the coordinate cannot be parsed or has
   *         a pseudo version.
   */
  @NonNull
  public static DVRCoordinate parseStaticCoordinate (@Nullable final String sCoordinate)
  {
    if (StringHelper.isEmpty (sCoordinate) || sCoordinate.isBlank ())
      throw new LocalizedIllegalArgumentException (LocalizedMessage.of (EUploadText.COORD_MISSING));
    final DVRCoordinate ret;
    try
    {
      ret = DVRCoordinate.parseOrThrow (sCoordinate.trim ());
    }
    catch (final DVRException | RuntimeException ex)
    {
      throw new LocalizedIllegalArgumentException (LocalizedMessage.of (EUploadText.COORD_INVALID, sCoordinate));
    }
    if (!ret.getVersionObj ().isStaticVersion ())
      throw new LocalizedIllegalArgumentException (LocalizedMessage.of (EUploadText.COORD_PSEUDO_VERSION,
                                                                        sCoordinate));
    return ret;
  }
}
