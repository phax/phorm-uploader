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

import java.time.OffsetDateTime;
import java.util.Locale;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.concurrent.Immutable;
import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.phorm.uploader.text.LocalizedMessage;

/**
 * The current state of a VES and of its status file (<code>.status</code>) in a repository. If a
 * VES has no status file, it is active and not deprecated.
 *
 * @author Philip Helger
 */
@Immutable
public final class VesStatusInfo
{
  /**
   * One item of the history of a status file.
   *
   * @author Philip Helger
   */
  @Immutable
  public static final class HistoryEntry
  {
    private final OffsetDateTime m_aChangeDateTime;
    private final String m_sAuthor;
    private final String m_sText;

    HistoryEntry (@Nullable final OffsetDateTime aChangeDateTime,
                  @Nullable final String sAuthor,
                  @Nullable final String sText)
    {
      m_aChangeDateTime = aChangeDateTime;
      m_sAuthor = sAuthor;
      m_sText = sText;
    }

    @Nullable
    public OffsetDateTime getChangeDateTime ()
    {
      return m_aChangeDateTime;
    }

    @Nullable
    public String getAuthor ()
    {
      return m_sAuthor;
    }

    @Nullable
    public String getText ()
    {
      return m_sText;
    }
  }

  private final String m_sRepositoryID;
  private final String m_sVESID;
  private final boolean m_bVESExists;
  private final boolean m_bStatusExists;
  private final boolean m_bDeprecated;
  private final String m_sDeprecationReason;
  private final String m_sReplacementVESID;
  private final OffsetDateTime m_aValidFrom;
  private final OffsetDateTime m_aValidTo;
  private final OffsetDateTime m_aStatusLastModified;
  private final ICommonsList <HistoryEntry> m_aHistory;
  private final LocalizedMessage m_aWarning;

  VesStatusInfo (@NonNull final String sRepositoryID,
                 @NonNull final String sVESID,
                 final boolean bVESExists,
                 final boolean bStatusExists,
                 final boolean bDeprecated,
                 @Nullable final String sDeprecationReason,
                 @Nullable final String sReplacementVESID,
                 @Nullable final OffsetDateTime aValidFrom,
                 @Nullable final OffsetDateTime aValidTo,
                 @Nullable final OffsetDateTime aStatusLastModified,
                 @NonNull final ICommonsList <HistoryEntry> aHistory,
                 @Nullable final LocalizedMessage aWarning)
  {
    ValueEnforcer.notNull (sRepositoryID, "RepositoryID");
    ValueEnforcer.notNull (sVESID, "VESID");
    ValueEnforcer.notNull (aHistory, "History");
    m_sRepositoryID = sRepositoryID;
    m_sVESID = sVESID;
    m_bVESExists = bVESExists;
    m_bStatusExists = bStatusExists;
    m_bDeprecated = bDeprecated;
    m_sDeprecationReason = sDeprecationReason;
    m_sReplacementVESID = sReplacementVESID;
    m_aValidFrom = aValidFrom;
    m_aValidTo = aValidTo;
    m_aStatusLastModified = aStatusLastModified;
    m_aHistory = new CommonsArrayList <> (aHistory);
    m_aWarning = aWarning;
  }

  @NonNull
  public String getRepositoryID ()
  {
    return m_sRepositoryID;
  }

  @NonNull
  public String getVESID ()
  {
    return m_sVESID;
  }

  /**
   * @return <code>true</code> if the <code>.ves</code> file exists in the repository
   */
  public boolean isVESExisting ()
  {
    return m_bVESExists;
  }

  /**
   * @return <code>true</code> if a <code>.status</code> file exists in the repository
   */
  public boolean isStatusExisting ()
  {
    return m_bStatusExists;
  }

  public boolean isDeprecated ()
  {
    return m_bDeprecated;
  }

  @Nullable
  public String getDeprecationReason ()
  {
    return m_sDeprecationReason;
  }

  @Nullable
  public String getReplacementVESID ()
  {
    return m_sReplacementVESID;
  }

  @Nullable
  public OffsetDateTime getValidFrom ()
  {
    return m_aValidFrom;
  }

  @Nullable
  public OffsetDateTime getValidTo ()
  {
    return m_aValidTo;
  }

  @Nullable
  public OffsetDateTime getStatusLastModified ()
  {
    return m_aStatusLastModified;
  }

  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <HistoryEntry> getAllHistory ()
  {
    return m_aHistory.getClone ();
  }

  /**
   * @return A warning in English if the status file cannot be read as a VES status, or if its hash
   *         value does not match its content or could not be verified, otherwise
   *         <code>null</code>.
   */
  @Nullable
  public String getWarning ()
  {
    return m_aWarning == null ? null : m_aWarning.getEnglish ();
  }

  /**
   * @param aDisplayLocale
   *        The locale to resolve the warning in. May not be <code>null</code>.
   * @return The warning in the locale, see {@link #getWarning()}, otherwise <code>null</code>.
   */
  @Nullable
  public String getWarning (@NonNull final Locale aDisplayLocale)
  {
    return m_aWarning == null ? null : m_aWarning.getText (aDisplayLocale);
  }
}
