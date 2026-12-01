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

import com.helger.annotation.Nonempty;
import com.helger.annotation.concurrent.Immutable;
import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.diver.repo.config.ConfiguredRepoStorage;
import com.helger.phorm.uploader.text.LocalizedMessage;

/**
 * A single repository of the repository configuration, together with the result of opening it. The
 * texts contain no secrets.
 *
 * @author Philip Helger
 */
@Immutable
public final class RepositoryEntry
{
  private final String m_sID;
  private final String m_sType;
  private final String m_sLocation;
  private final boolean m_bWritableConfigured;
  private final ERepositoryAccess m_eReadable;
  private final ERepositoryAccess m_eWritable;
  private final ICommonsList <LocalizedMessage> m_aErrors;
  private final ICommonsList <LocalizedMessage> m_aWarnings;
  private final ConfiguredRepoStorage m_aStorage;

  /**
   * Constructor
   *
   * @param sID
   *        The repository ID. May neither be <code>null</code> nor empty.
   * @param sType
   *        The repository type, like <code>localfs</code>. May neither be <code>null</code> nor
   *        empty.
   * @param sLocation
   *        The location of the repository without secrets. May be <code>null</code> if it cannot be
   *        determined.
   * @param bWritableConfigured
   *        <code>true</code> if the configuration allows writing to the repository.
   * @param eReadable
   *        Can the repository be read? May not be <code>null</code>.
   * @param eWritable
   *        Can the repository be written? May not be <code>null</code>.
   * @param aErrors
   *        The error messages. If not empty the repository could not be opened.
   * @param aWarnings
   *        The warning messages.
   * @param aStorage
   *        The opened storage. May be <code>null</code> if opening failed. The registry owns it.
   */
  RepositoryEntry (@NonNull @Nonempty final String sID,
                   @NonNull @Nonempty final String sType,
                   @Nullable final String sLocation,
                   final boolean bWritableConfigured,
                   @NonNull final ERepositoryAccess eReadable,
                   @NonNull final ERepositoryAccess eWritable,
                   @NonNull final ICommonsList <LocalizedMessage> aErrors,
                   @NonNull final ICommonsList <LocalizedMessage> aWarnings,
                   @Nullable final ConfiguredRepoStorage aStorage)
  {
    ValueEnforcer.notEmpty (sID, "ID");
    ValueEnforcer.notEmpty (sType, "Type");
    ValueEnforcer.notNull (eReadable, "Readable");
    ValueEnforcer.notNull (eWritable, "Writable");
    ValueEnforcer.notNull (aErrors, "Errors");
    ValueEnforcer.notNull (aWarnings, "Warnings");
    m_sID = sID;
    m_sType = sType;
    m_sLocation = sLocation;
    m_bWritableConfigured = bWritableConfigured;
    m_eReadable = eReadable;
    m_eWritable = eWritable;
    m_aErrors = new CommonsArrayList <> (aErrors);
    m_aWarnings = new CommonsArrayList <> (aWarnings);
    m_aStorage = aStorage;
  }

  @NonNull
  @Nonempty
  public String getID ()
  {
    return m_sID;
  }

  @NonNull
  @Nonempty
  public String getType ()
  {
    return m_sType;
  }

  /**
   * @return The location of the repository without any secrets. May be <code>null</code>.
   */
  @Nullable
  public String getLocation ()
  {
    return m_sLocation;
  }

  /**
   * @return <code>true</code> if the repository configuration contains <code>writable="true"</code>
   */
  public boolean isWritableConfigured ()
  {
    return m_bWritableConfigured;
  }

  @NonNull
  public ERepositoryAccess getReadable ()
  {
    return m_eReadable;
  }

  /**
   * @return {@link ERepositoryAccess#YES} only if writing is configured and possible,
   *         {@link ERepositoryAccess#NO} if it is not configured or not possible and
   *         {@link ERepositoryAccess#UNKNOWN} if it is configured but cannot be verified without
   *         accessing the network. This is never {@link ERepositoryAccess#YES} for a repository
   *         that could not be opened.
   */
  @NonNull
  public ERepositoryAccess getWritable ()
  {
    return m_eWritable;
  }

  /**
   * @return The error messages in English. Never <code>null</code>.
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
   * @return The error messages in the locale. Never <code>null</code>.
   */
  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <String> getAllErrors (@NonNull final Locale aDisplayLocale)
  {
    return m_aErrors.getAllMapped (x -> x.getText (aDisplayLocale));
  }

  /**
   * @return The warning messages in English. Never <code>null</code>.
   */
  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <String> getAllWarnings ()
  {
    return m_aWarnings.getAllMapped (LocalizedMessage::getEnglish);
  }

  /**
   * @param aDisplayLocale
   *        The locale to resolve the messages in. May not be <code>null</code>.
   * @return The warning messages in the locale. Never <code>null</code>.
   */
  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <String> getAllWarnings (@NonNull final Locale aDisplayLocale)
  {
    return m_aWarnings.getAllMapped (x -> x.getText (aDisplayLocale));
  }

  /**
   * @return <code>true</code> if the repository could be opened.
   */
  public boolean isOpen ()
  {
    return m_aStorage != null;
  }

  /**
   * @return The opened repository storage or <code>null</code> if the repository could not be
   *         opened. The storage is owned by the {@link RepositoryRegistry} and is closed when the
   *         repository configuration is reloaded - don't keep it across requests.
   */
  @Nullable
  public ConfiguredRepoStorage getStorage ()
  {
    return m_aStorage;
  }
}
