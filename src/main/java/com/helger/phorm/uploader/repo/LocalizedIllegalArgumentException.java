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

import com.helger.base.enforce.ValueEnforcer;
import com.helger.phorm.uploader.text.LocalizedMessage;

/**
 * An {@link IllegalArgumentException} with a message that can be shown to the user in German and
 * English. {@link #getMessage()} returns the English text.
 *
 * @author Philip Helger
 */
public class LocalizedIllegalArgumentException extends IllegalArgumentException
{
  private final LocalizedMessage m_aMessage;

  public LocalizedIllegalArgumentException (@NonNull final LocalizedMessage aMessage)
  {
    super (ValueEnforcer.notNull (aMessage, "Message").getEnglish ());
    m_aMessage = aMessage;
  }

  /**
   * @return The localized message. Never <code>null</code>.
   */
  @NonNull
  public final LocalizedMessage getMessageObject ()
  {
    return m_aMessage;
  }

  /**
   * @param aDisplayLocale
   *        The locale to resolve the message in. May not be <code>null</code>.
   * @return The message in the locale. Never <code>null</code>.
   */
  @NonNull
  public final String getMessage (@NonNull final Locale aDisplayLocale)
  {
    return m_aMessage.getText (aDisplayLocale);
  }
}
