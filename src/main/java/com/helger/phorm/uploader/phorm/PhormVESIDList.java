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
package com.helger.phorm.uploader.phorm;

import java.time.OffsetDateTime;
import java.util.Locale;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.concurrent.Immutable;
import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.diver.api.coord.DVRCoordinate;
import com.helger.phorm.client.PhormVESID;
import com.helger.phorm.uploader.text.LocalizedMessage;

/**
 * The list of VESIDs that phorm offers, as read from <code>GET /api/get/vesids</code>, or the
 * reason why it is not available. Only the IDs are used (owner decision), never the content.
 *
 * @author Philip Helger
 */
@Immutable
public final class PhormVESIDList
{
  private final ICommonsList <PhormVESID> m_aAll;
  private final LocalizedMessage m_aMessage;
  private final OffsetDateTime m_aReadAt;

  private PhormVESIDList (@NonNull final ICommonsList <PhormVESID> aAll,
                          @Nullable final LocalizedMessage aMessage,
                          @NonNull final OffsetDateTime aReadAt)
  {
    m_aAll = aAll;
    m_aMessage = aMessage;
    m_aReadAt = aReadAt;
  }

  /**
   * @return A list that is available.
   * @param aAll
   *        All VESIDs including the deprecated ones. May not be <code>null</code>.
   */
  @NonNull
  public static PhormVESIDList available (@NonNull final Iterable <PhormVESID> aAll)
  {
    ValueEnforcer.notNull (aAll, "All");
    return new PhormVESIDList (new CommonsArrayList <> (aAll), null, OffsetDateTime.now ());
  }

  /**
   * @return A list that is not available.
   * @param aMessage
   *        The reason. May not be <code>null</code>.
   */
  @NonNull
  public static PhormVESIDList unavailable (@NonNull final LocalizedMessage aMessage)
  {
    ValueEnforcer.notNull (aMessage, "Message");
    return new PhormVESIDList (new CommonsArrayList <> (), aMessage, OffsetDateTime.now ());
  }

  /**
   * @return <code>true</code> if the list was read from phorm
   */
  public boolean isAvailable ()
  {
    return m_aMessage == null;
  }

  /**
   * @return The reason why the list is not available, in English, or <code>null</code> if it is
   *         available.
   */
  @Nullable
  public String getMessage ()
  {
    return m_aMessage == null ? null : m_aMessage.getEnglish ();
  }

  /**
   * @param aDisplayLocale
   *        The locale to resolve the message in. May not be <code>null</code>.
   * @return The reason why the list is not available, in the locale, or <code>null</code> if it is
   *         available.
   */
  @Nullable
  public String getMessage (@NonNull final Locale aDisplayLocale)
  {
    return m_aMessage == null ? null : m_aMessage.getText (aDisplayLocale);
  }

  @NonNull
  public OffsetDateTime getReadAt ()
  {
    return m_aReadAt;
  }

  /**
   * @return All VESIDs including the deprecated ones and the ones from external repositories.
   */
  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <PhormVESID> getAll ()
  {
    return m_aAll.getClone ();
  }

  /**
   * @return The VESIDs that are built into phorm (not loaded from an external repository), also
   *         the deprecated ones.
   */
  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <PhormVESID> getAllBuiltIn ()
  {
    return m_aAll.getAll (PhormVESID::isBuiltIn);
  }

  /**
   * @return The number of VESIDs, including the deprecated ones.
   */
  public int size ()
  {
    return m_aAll.size ();
  }

  /**
   * @param aVESID
   *        The static VESID to check. May not be <code>null</code>.
   * @return <code>true</code> if a built-in VES with this ID exists.
   */
  public boolean containsBuiltIn (@NonNull final DVRCoordinate aVESID)
  {
    final String sID = aVESID.getAsSingleID ();
    return m_aAll.containsAny (x -> x.isBuiltIn () && x.getVESID ().getAsSingleID ().equals (sID));
  }
}
