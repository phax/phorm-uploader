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

import java.nio.charset.StandardCharsets;
import java.util.Locale;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.Nonnegative;
import com.helger.annotation.style.ReturnsMutableObject;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.string.StringHelper;

/**
 * The common input of the publishing wizards: a file (or a ZIP) and the data of the VES that is
 * generated for it. The resource is stored as <code>&lt;group&gt;:&lt;resource
 * artifact&gt;:&lt;resource version&gt;</code>, the VES as
 * <code>&lt;group&gt;:&lt;artifact&gt;:&lt;version&gt;</code>. All texts are trimmed; empty texts
 * are <code>null</code>.
 *
 * @author Philip Helger
 */
public abstract class AbstractWizardRequest
{
  private final String m_sRepositoryID;
  private final String m_sGroupID;
  private final String m_sArtifactID;
  private final String m_sVersion;
  private final String m_sName;
  private final String m_sReleased;
  private final String m_sLicenseSpdxID;
  private final String m_sLicenseName;
  private final String m_sRequires;
  private final String m_sResourceArtifactID;
  private final String m_sResourceVersion;
  private final String m_sMain;
  private final String m_sFileName;
  private final byte [] m_aContent;
  private final int m_nIgnoredZipEntries;

  @Nullable
  private static String _trim (@Nullable final String s)
  {
    final String ret = StringHelper.trim (s);
    return StringHelper.isEmpty (ret) ? null : ret;
  }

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
   *        <code>&lt;artifact&gt;</code> plus the default suffix of the wizard is used.
   * @param sResourceVersion
   *        The version of the resource. May be <code>null</code>, then the version of the VES is
   *        used.
   * @param sMain
   *        The path of the main XML Schema inside the ZIP. May be <code>null</code> - if the ZIP
   *        contains exactly one XML Schema, that is used. Ignored for a single XSD.
   * @param sFileName
   *        The name of the uploaded file; the extension selects the resource type. May be
   *        <code>null</code> if not provided.
   * @param aContent
   *        The content of the uploaded file. May not be <code>null</code>.
   */
  protected AbstractWizardRequest (@Nullable final String sRepositoryID,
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
    ValueEnforcer.notNull (aContent, "Content");
    m_sRepositoryID = _trim (sRepositoryID);
    m_sGroupID = _trim (sGroupID);
    m_sArtifactID = _trim (sArtifactID);
    m_sVersion = _trim (sVersion);
    m_sName = _trim (sName);
    m_sReleased = _trim (sReleased);
    m_sLicenseSpdxID = _trim (sLicenseSpdxID);
    m_sLicenseName = _trim (sLicenseName);
    m_sRequires = _trim (sRequires);
    m_sResourceArtifactID = _trim (sResourceArtifactID);
    m_sResourceVersion = _trim (sResourceVersion);
    m_sMain = _trim (sMain);
    m_sFileName = _trim (sFileName);
    m_aContent = aContent;
    m_nIgnoredZipEntries = ".zip".equals (UploadHelper.getFileExt (m_sFileName)) ? ZipHelper.countIgnoredEntries (aContent)
                                                                                  : 0;
  }

  /**
   * @return The number of entries of the folder <code>__MACOSX/</code> in the uploaded ZIP (metadata
   *         that macOS adds), they are ignored. 0 for anything else.
   */
  @Nonnegative
  public final int getIgnoredZipEntryCount ()
  {
    return m_nIgnoredZipEntries;
  }

  @Nullable
  public String getRepositoryID ()
  {
    return m_sRepositoryID;
  }

  @Nullable
  public String getGroupID ()
  {
    return m_sGroupID;
  }

  @Nullable
  public String getArtifactID ()
  {
    return m_sArtifactID;
  }

  @Nullable
  public String getVersion ()
  {
    return m_sVersion;
  }

  @Nullable
  public String getName ()
  {
    return m_sName;
  }

  @Nullable
  public String getReleased ()
  {
    return m_sReleased;
  }

  @Nullable
  public String getLicenseSpdxID ()
  {
    return m_sLicenseSpdxID;
  }

  @Nullable
  public String getLicenseName ()
  {
    return m_sLicenseName;
  }

  @Nullable
  public String getRequires ()
  {
    return m_sRequires;
  }

  /**
   * @return The artifact ID of the resource, never empty if the artifact ID of the VES is set.
   */
  @Nullable
  public String getResourceArtifactID ()
  {
    if (m_sResourceArtifactID != null)
      return m_sResourceArtifactID;
    return m_sArtifactID == null ? null : m_sArtifactID + getDefaultResourceSuffix ();
  }

  /**
   * @return The version of the resource, defaults to the version of the VES.
   */
  @Nullable
  public String getResourceVersion ()
  {
    return m_sResourceVersion != null ? m_sResourceVersion : m_sVersion;
  }

  @Nullable
  public String getMain ()
  {
    return m_sMain;
  }

  @Nullable
  public String getFileName ()
  {
    return m_sFileName;
  }

  /**
   * @return The file extension with a leading dot in lower case, e.g. <code>.zip</code>.
   *         <code>null</code> if the file has none.
   */
  @Nullable
  public String getFileExt ()
  {
    return UploadHelper.getFileExt (m_sFileName);
  }

  /**
   * @return The suffix that is appended to the artifact ID of the VES to get the default artifact
   *         ID of the resource, e.g. <code>-xsd</code>. Never <code>null</code>.
   */
  @NonNull
  protected abstract String getDefaultResourceSuffix ();

  /**
   * @return The values that are part of the fingerprint in addition to the common ones, e.g. the
   *         mode. Never <code>null</code>.
   */
  @NonNull
  protected String getFingerprintExtras ()
  {
    return "";
  }

  @NonNull
  @ReturnsMutableObject
  public byte [] getContent ()
  {
    return m_aContent;
  }

  /**
   * @return A fingerprint of all inputs including the content. It is used to find out if a check
   *         result is still valid.
   */
  @NonNull
  public String getFingerprint ()
  {
    final StringBuilder aSB = new StringBuilder ();
    for (final String s : new String [] { m_sRepositoryID,
                                          m_sGroupID,
                                          m_sArtifactID,
                                          m_sVersion,
                                          m_sName,
                                          m_sReleased,
                                          m_sLicenseSpdxID,
                                          m_sLicenseName,
                                          m_sRequires,
                                          getResourceArtifactID (),
                                          getResourceVersion (),
                                          m_sMain,
                                          m_sFileName == null ? null : m_sFileName.toLowerCase (Locale.ROOT) })
      aSB.append (s == null ? "" : s).append ('\u0001');
    aSB.append (getFingerprintExtras ()).append ('\u0001');
    aSB.append (UploadHelper.getSha256Hex (m_aContent));
    return UploadHelper.getSha256Hex (aSB.toString ().getBytes (StandardCharsets.UTF_8));
  }
}
