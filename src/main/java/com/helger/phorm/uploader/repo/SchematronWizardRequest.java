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

import com.helger.annotation.concurrent.Immutable;

/**
 * The input of the wizard "Publish Schematron / XSLT": a Schematron (<code>.sch</code>), a ZIP with
 * a Schematron and the files it includes (<code>.zip</code>) or an XSLT (<code>.xslt</code>,
 * <code>.xsl</code>), the mode, the engine, and the data of the VES that is generated for it. The
 * resource is stored as
 * <code>&lt;group&gt;:&lt;resource artifact&gt;:&lt;resource version&gt;</code>, the VES as
 * <code>&lt;group&gt;:&lt;artifact&gt;:&lt;version&gt;</code>. All texts are trimmed; empty texts
 * are <code>null</code>.
 *
 * @author Philip Helger
 */
@Immutable
public final class SchematronWizardRequest extends AbstractWizardRequest
{
  private final ESchematronWizardMode m_eRequestedMode;
  private final ESchematronWizardEngine m_eEngine;

  /**
   * Constructor
   *
   * @param eMode
   *        The mode. May be <code>null</code>, then {@link ESchematronWizardMode#XSLT} is used for
   *        an XSLT file and {@link ESchematronWizardMode#AS_IS} for everything else.
   * @param eEngine
   *        The engine of the VES (mode "as is") or of the transpilation (mode "transpile"). May be
   *        <code>null</code>, then {@link ESchematronWizardEngine#DEFAULT} is used. Not used for an
   *        XSLT.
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
   *        <code>&lt;artifact&gt;-sch</code> (mode "as is") or <code>&lt;artifact&gt;-xslt</code>
   *        is used.
   * @param sResourceVersion
   *        The version of the resource. May be <code>null</code>, then the version of the VES is
   *        used.
   * @param sMain
   *        The path of the main Schematron inside the ZIP. May be <code>null</code> - if the ZIP
   *        contains exactly one Schematron, that is used. Ignored for other files.
   * @param sFileName
   *        The name of the uploaded file; the extension (<code>.sch</code>, <code>.zip</code>,
   *        <code>.xslt</code> or <code>.xsl</code>) selects the kind of input. May be
   *        <code>null</code> if not provided.
   * @param aContent
   *        The content of the file. May not be <code>null</code>.
   */
  public SchematronWizardRequest (@Nullable final ESchematronWizardMode eMode,
                                  @Nullable final ESchematronWizardEngine eEngine,
                                  @Nullable final String sRepositoryID,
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
           aContent);
    m_eRequestedMode = eMode;
    m_eEngine = eEngine != null ? eEngine : ESchematronWizardEngine.DEFAULT;
  }

  /**
   * @return <code>true</code> for a <code>.xslt</code> or <code>.xsl</code> file.
   */
  public boolean isXsltInput ()
  {
    final String sExt = getFileExt ();
    return ".xslt".equals (sExt) || ".xsl".equals (sExt);
  }

  /**
   * @return <code>true</code> for a <code>.zip</code> file.
   */
  public boolean isZipInput ()
  {
    return ".zip".equals (getFileExt ());
  }

  /**
   * @return <code>true</code> for a <code>.sch</code> file.
   */
  public boolean isSchInput ()
  {
    return ".sch".equals (getFileExt ());
  }

  /**
   * @return <code>true</code> if the file extension is one the wizard can handle.
   */
  public boolean isSupportedInput ()
  {
    return isXsltInput () || isZipInput () || isSchInput ();
  }

  /**
   * @return The mode, never <code>null</code>.
   */
  @NonNull
  public ESchematronWizardMode getMode ()
  {
    if (m_eRequestedMode != null)
      return m_eRequestedMode;
    return isXsltInput () ? ESchematronWizardMode.XSLT : ESchematronWizardMode.AS_IS;
  }

  /**
   * @return The engine of the VES or of the transpilation, never <code>null</code>.
   */
  @NonNull
  public ESchematronWizardEngine getEngine ()
  {
    return m_eEngine;
  }

  @Override
  @NonNull
  protected String getDefaultResourceSuffix ()
  {
    return getMode () == ESchematronWizardMode.AS_IS ? "-sch" : "-xslt";
  }

  @Override
  @NonNull
  protected String getFingerprintExtras ()
  {
    return getMode ().getID () + "\u0001" + m_eEngine.getID ();
  }
}
