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

import java.time.LocalDateTime;
import java.util.Locale;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.concurrent.Immutable;
import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.string.StringHelper;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.phorm.uploader.text.LocalizedMessage;

/**
 * The result of reading the repository configuration and opening all repositories in it.
 *
 * @author Philip Helger
 */
@Immutable
public final class RepositoryLoadResult
{
  private final String m_sConfigFile;
  private final ICommonsList <LocalizedMessage> m_aErrors;
  private final ICommonsList <RepositoryEntry> m_aEntries;
  private final LocalDateTime m_aLoadDT;

  RepositoryLoadResult (@Nullable final String sConfigFile,
                        @NonNull final ICommonsList <LocalizedMessage> aErrors,
                        @NonNull final ICommonsList <RepositoryEntry> aEntries,
                        @NonNull final LocalDateTime aLoadDT)
  {
    ValueEnforcer.notNull (aErrors, "Errors");
    ValueEnforcer.notNull (aEntries, "Entries");
    ValueEnforcer.notNull (aLoadDT, "LoadDT");
    m_sConfigFile = sConfigFile;
    m_aErrors = new CommonsArrayList <> (aErrors);
    m_aEntries = new CommonsArrayList <> (aEntries);
    m_aLoadDT = aLoadDT;
  }

  /**
   * @return The path of the repository configuration file as configured. <code>null</code> if no
   *         file was configured.
   */
  @Nullable
  public String getConfigFile ()
  {
    return m_sConfigFile;
  }

  /**
   * @return <code>true</code> if a repository configuration file is configured.
   */
  public boolean isConfigured ()
  {
    return StringHelper.isNotEmpty (m_sConfigFile);
  }

  /**
   * @return The errors that are not specific to a single repository, e.g. if the configuration file
   *         cannot be read. Never <code>null</code>.
   */
  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <String> getAllErrors ()
  {
    return m_aErrors.getAllMapped (LocalizedMessage::getEnglish);
  }

  /**
   * @param aDisplayLocale
   *        The locale to resolve the messages in. May not be <code>null</code>.
   * @return The errors that are not specific to a single repository in the locale. Never
   *         <code>null</code>.
   */
  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <String> getAllErrors (@NonNull final Locale aDisplayLocale)
  {
    return m_aErrors.getAllMapped (x -> x.getText (aDisplayLocale));
  }

  /**
   * @return All repositories in the order of the configuration, including those that could not be
   *         opened. Never <code>null</code>.
   */
  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <RepositoryEntry> getAllEntries ()
  {
    return m_aEntries.getClone ();
  }

  @Nullable
  public RepositoryEntry getEntryOfID (@Nullable final String sID)
  {
    return m_aEntries.findFirst (x -> x.getID ().equals (sID));
  }

  @NonNull
  public LocalDateTime getLoadDateTime ()
  {
    return m_aLoadDT;
  }

  /**
   * Close all opened repository storages of this result. The result must not be used afterwards.
   */
  void close ()
  {
    for (final RepositoryEntry aEntry : m_aEntries)
      if (aEntry.getStorage () != null)
        aEntry.getStorage ().close ();
  }
}
