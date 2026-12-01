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

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.Nonnegative;
import com.helger.annotation.concurrent.Immutable;

/**
 * The input of the wizard "Publish XSD": an XML Schema (single <code>.xsd</code>) or a ZIP with the
 * XML Schema and everything it includes or imports (<code>.zip</code>), and the data of the VES
 * that is generated for it. The resource is stored as <code>&lt;group&gt;:&lt;resource
 * artifact&gt;:&lt;resource version&gt;</code>, the VES as
 * <code>&lt;group&gt;:&lt;artifact&gt;:&lt;version&gt;</code>. All texts are trimmed; empty texts
 * are <code>null</code>.
 *
 * @author Philip Helger
 */
@Immutable
public final class XsdWizardRequest extends AbstractWizardRequest
{
  private final int m_nIgnoredZipEntries;

  /**
   * Constructor
   *
   * @param sRepositoryID
   *        The ID of the target repository. May be <code>null</code> if not selected.
   * @param sGroupID
   *        The group ID of the VES and the resource. May be <code>null</code> if not provided.
   * @param sArtifactID
   *        The artifact ID of the VES. May be <code>null</code> if not provided.
   * @param sVersion
   *        The version of the VES. May be <code>null</code> if not provided.
   * @param sName
   *        The display name of the VES. May be <code>null</code> if not provided.
   * @param sReleased
   *        The optional release date of the VES as <code>yyyy-MM-dd</code>. May be
   *        <code>null</code>.
   * @param sLicenseSpdxID
   *        The optional SPDX ID of the license of the rules. May be <code>null</code>.
   * @param sLicenseName
   *        The optional name of the license of the rules. May be <code>null</code>; if the SPDX ID
   *        is given it is taken from the SPDX list.
   * @param sRequires
   *        The optional VES that is executed first, as <code>groupID:artifactID:version</code>. It
   *        must exist in the target repository. May be <code>null</code>.
   * @param sResourceArtifactID
   *        The artifact ID of the resource. May be <code>null</code>, then
   *        <code>&lt;artifact&gt;-xsd</code> is used.
   * @param sResourceVersion
   *        The version of the resource. May be <code>null</code>, then the version of the VES is
   *        used.
   * @param sMain
   *        The path of the main XML Schema inside the ZIP. May be <code>null</code> - if the ZIP
   *        contains exactly one XML Schema, that is used. Ignored for a single XSD.
   * @param sFileName
   *        The name of the uploaded file; the extension (<code>.xsd</code> or <code>.zip</code>)
   *        selects the resource type. May be <code>null</code> if not provided.
   * @param aContent
   *        The content of the uploaded file. May not be <code>null</code>.
   */
  public XsdWizardRequest (@Nullable final String sRepositoryID,
                           @Nullable final String sGroupID,
                           @Nullable final String sArtifactID,
                           @Nullable final String sVersion,
                           @Nullable final String sName,
                           @Nullable final String sReleased,
                           @Nullable final String sLicenseSpdxID,
                           @Nullable final String sLicenseName,
                           @Nullable final String sRequires,
                           @Nullable final String sResourceArtifactID,
                           @Nullable final String sResourceVersion,
                           @Nullable final String sMain,
                           @Nullable final String sFileName,
                           @NonNull final byte [] aContent)
  {
    super (sRepositoryID,
           sGroupID,
           sArtifactID,
           sVersion,
           sName,
           sReleased,
           sLicenseSpdxID,
           sLicenseName,
           sRequires,
           sResourceArtifactID,
           sResourceVersion,
           sMain,
           sFileName,
           _cleanContent (sFileName, aContent));
    m_nIgnoredZipEntries = ".zip".equals (UploadHelper.getFileExt (sFileName)) ? ZipHelper.countIgnoredEntries (aContent)
                                                                                : 0;
  }

  /**
   * A ZIP from macOS contains the folder <code>__MACOSX/</code> with metadata files that are named
   * like the real files. They are removed once here, so that the checks, the hash and the stored
   * file all refer to the same ZIP (the upload check of ph-scuba rejects them).
   */
  @NonNull
  private static byte [] _cleanContent (@Nullable final String sFileName, @NonNull final byte [] aContent)
  {
    return ".zip".equals (UploadHelper.getFileExt (sFileName)) ? ZipHelper.withoutIgnoredEntries (aContent) : aContent;
  }

  /**
   * @return The number of entries of the folder <code>__MACOSX/</code> that were removed from the
   *         uploaded ZIP. 0 for anything else.
   */
  @Nonnegative
  public int getIgnoredZipEntryCount ()
  {
    return m_nIgnoredZipEntries;
  }

  @Override
  @NonNull
  protected String getDefaultResourceSuffix ()
  {
    return "-xsd";
  }

  /**
   * @return <code>xsd</code> for a single XML Schema, <code>zip</code> for a ZIP, <code>null</code>
   *         for any other file extension or if there is no file name.
   */
  @Nullable
  public String getResourceType ()
  {
    final String sExt = getFileExt ();
    if (".xsd".equals (sExt))
      return "xsd";
    if (".zip".equals (sExt))
      return "zip";
    return null;
  }
}
