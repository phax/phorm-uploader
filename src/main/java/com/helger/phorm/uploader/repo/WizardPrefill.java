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
import com.helger.phorm.uploader.text.LocalizedMessage;

/**
 * The values of an existing VES, to prefill the form of the wizard "Publish XSD" ("form prefill").
 * Only the values are taken, no file is copied.
 *
 * @author Philip Helger
 */
@Immutable
public final class WizardPrefill
{
  private final LocalizedMessage m_aError;
  private final String m_sGroupID;
  private final String m_sArtifactID;
  private final String m_sVersion;
  private final String m_sName;
  private final String m_sReleased;
  private final String m_sLicenseSpdxID;
  private final String m_sLicenseName;
  private final String m_sRequires;
  private final String m_sResourceArtifactID;
  private final String m_sMain;
  private final String m_sResourceType;
  private final String m_sEngine;

  WizardPrefill (@Nullable final LocalizedMessage aError,
                    @Nullable final String sGroupID,
                    @Nullable final String sArtifactID,
                    @Nullable final String sVersion,
                    @Nullable final String sName,
                    @Nullable final String sReleased,
                    @Nullable final String sLicenseSpdxID,
                    @Nullable final String sLicenseName,
                    @Nullable final String sRequires,
                    @Nullable final String sResourceArtifactID,
                    @Nullable final String sMain,
                    @Nullable final String sResourceType,
                    @Nullable final String sEngine)
  {
    m_aError = aError;
    m_sGroupID = sGroupID;
    m_sArtifactID = sArtifactID;
    m_sVersion = sVersion;
    m_sName = sName;
    m_sReleased = sReleased;
    m_sLicenseSpdxID = sLicenseSpdxID;
    m_sLicenseName = sLicenseName;
    m_sRequires = sRequires;
    m_sResourceArtifactID = sResourceArtifactID;
    m_sMain = sMain;
    m_sResourceType = sResourceType;
    m_sEngine = sEngine;
  }

  @NonNull
  static WizardPrefill createError (@NonNull final LocalizedMessage aError)
  {
    return new WizardPrefill (aError, null, null, null, null, null, null, null, null, null, null, null, null);
  }

  /**
   * @return The reason why the prefill is not possible, in English as used in the log.
   *         <code>null</code> if it worked.
   */
  @Nullable
  public String getError ()
  {
    return m_aError == null ? null : m_aError.getEnglish ();
  }

  /**
   * @param aDisplayLocale
   *        The locale to resolve the reason in. May not be <code>null</code>.
   * @return The reason why the prefill is not possible, in the locale. <code>null</code> if it
   *         worked.
   */
  @Nullable
  public String getError (@NonNull final Locale aDisplayLocale)
  {
    return m_aError == null ? null : m_aError.getText (aDisplayLocale);
  }

  public boolean isSuccess ()
  {
    return m_aError == null;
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

  /**
   * @return The version of the existing VES. A new version must be chosen by the user.
   */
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

  @Nullable
  public String getResourceArtifactID ()
  {
    return m_sResourceArtifactID;
  }

  @Nullable
  public String getMain ()
  {
    return m_sMain;
  }

  /**
   * @return The resource type of the Schematron section (<code>sch</code> or <code>xslt</code>).
   *         <code>null</code> for an XSD.
   */
  @Nullable
  public String getResourceType ()
  {
    return m_sResourceType;
  }

  /**
   * @return The engine ID of the Schematron section. <code>null</code> for an XSD or if none is
   *         set.
   */
  @Nullable
  public String getEngine ()
  {
    return m_sEngine;
  }
}
