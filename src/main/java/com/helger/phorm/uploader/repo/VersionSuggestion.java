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

import java.util.List;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.concurrent.Immutable;
import com.helger.base.version.Version;
import com.helger.diver.api.version.DVRVersion;

/**
 * The suggestion for the next version of an artefact: the next major, minor and micro version,
 * based on the highest <b>release</b> version in the repository. Versions with a qualifier (like
 * <code>-SNAPSHOT</code>) are ignored as a base, because they are not final. If the repository has
 * no release version yet, only <code>1.0.0</code> is suggested.
 *
 * @author Philip Helger
 */
@Immutable
public final class VersionSuggestion
{
  private final String m_sBase;
  private final String m_sMajor;
  private final String m_sMinor;
  private final String m_sMicro;

  private VersionSuggestion (@Nullable final String sBase,
                             @NonNull final String sMajor,
                             @Nullable final String sMinor,
                             @Nullable final String sMicro)
  {
    m_sBase = sBase;
    m_sMajor = sMajor;
    m_sMinor = sMinor;
    m_sMicro = sMicro;
  }

  /**
   * @return The highest release version the suggestions are based on. <code>null</code> if there is
   *         no release version.
   */
  @Nullable
  public String getBase ()
  {
    return m_sBase;
  }

  /**
   * @return The next major version, e.g. <code>2.0.0</code>. Never <code>null</code>.
   */
  @NonNull
  public String getNextMajor ()
  {
    return m_sMajor;
  }

  /**
   * @return The next minor version, e.g. <code>1.1.0</code>. <code>null</code> if there is no
   *         release version.
   */
  @Nullable
  public String getNextMinor ()
  {
    return m_sMinor;
  }

  /**
   * @return The next micro version, e.g. <code>1.0.1</code>. <code>null</code> if there is no
   *         release version.
   */
  @Nullable
  public String getNextMicro ()
  {
    return m_sMicro;
  }

  @NonNull
  private static String _fmt (final int nMajor, final int nMinor, final int nMicro)
  {
    return new Version (nMajor, nMinor, nMicro).getAsStringMajorMinorMicro ();
  }

  /**
   * Create the suggestion from the existing versions of an artefact.
   *
   * @param aVersions
   *        The existing versions as returned by the repository browser. May not be
   *        <code>null</code>; may be empty.
   * @return Never <code>null</code>.
   */
  @NonNull
  public static VersionSuggestion create (@NonNull final List <RepositoryVersionInfo> aVersions)
  {
    Version aBase = null;
    for (final RepositoryVersionInfo aInfo : aVersions)
    {
      final DVRVersion aVersion = DVRVersion.parseOrNull (aInfo.getVersion ());
      if (aVersion == null || !aVersion.isStaticVersion ())
        continue;
      final Version aStatic = aVersion.getStaticVersion ();
      // Versions with a qualifier (SNAPSHOT and others) are no base
      if (aStatic.hasQualifier ())
        continue;
      if (aBase == null || aStatic.compareTo (aBase) > 0)
        aBase = aStatic;
    }
    if (aBase == null)
      return new VersionSuggestion (null, _fmt (1, 0, 0), null, null);
    return new VersionSuggestion (_fmt (aBase.getMajor (), aBase.getMinor (), aBase.getMicro ()),
                                  _fmt (aBase.getMajor () + 1, 0, 0),
                                  _fmt (aBase.getMajor (), aBase.getMinor () + 1, 0),
                                  _fmt (aBase.getMajor (), aBase.getMinor (), aBase.getMicro () + 1));
  }
}
