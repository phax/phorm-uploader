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
package com.helger.phorm.uploader.text;

import java.util.Locale;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.concurrent.Immutable;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.string.StringHelper;
import com.helger.phorm.uploader.config.CApp;
import com.helger.text.display.IHasDisplayTextWithArgs;

/**
 * A message that is resolved when it is shown: a text of one of the text enums (German and English)
 * plus its arguments, or - for texts that come from other libraries or exceptions - a fixed text
 * that is not translated. The services create messages, the pages resolve them with the display
 * locale of the user. {@link #toString()} and {@link #getEnglish()} return the English text, which
 * is what the log and the audit trail contain.<br>
 * The arguments are converted to strings when the message is created, so that numbers are not
 * formatted with a locale specific grouping.
 *
 * @author Philip Helger
 */
@Immutable
public final class LocalizedMessage
{
  private final IHasDisplayTextWithArgs m_aText;
  private final Object [] m_aArgs;
  private final String m_sPlain;

  private LocalizedMessage (@Nullable final IHasDisplayTextWithArgs aText,
                            @Nullable final Object [] aArgs,
                            @Nullable final String sPlain)
  {
    m_aText = aText;
    m_aArgs = aArgs;
    m_sPlain = sPlain;
  }

  @Nullable
  private Object [] _resolveArgs (@NonNull final Locale aDisplayLocale)
  {
    if (m_aArgs == null)
      return null;
    final Object [] ret = new Object [m_aArgs.length];
    for (int i = 0; i < ret.length; ++i)
      ret[i] = m_aArgs[i] instanceof final LocalizedMessage aMsg ? aMsg.getText (aDisplayLocale) : m_aArgs[i];
    return ret;
  }

  /**
   * @param aDisplayLocale
   *        The locale to resolve the text in. May not be <code>null</code>.
   * @return The text in the locale, or the English text if there is no text in that locale. Never
   *         <code>null</code>.
   */
  @NonNull
  public String getText (@NonNull final Locale aDisplayLocale)
  {
    ValueEnforcer.notNull (aDisplayLocale, "DisplayLocale");
    if (m_aText == null)
      return m_sPlain;
    String ret = m_aText.getDisplayTextWithArgs (aDisplayLocale, _resolveArgs (aDisplayLocale));
    if (ret == null)
      ret = m_aText.getDisplayTextWithArgs (CApp.DEFAULT_LOCALE, _resolveArgs (CApp.DEFAULT_LOCALE));
    return StringHelper.getNotNull (ret);
  }

  /**
   * @return The English text, as used in the log and the audit trail. Never <code>null</code>.
   */
  @NonNull
  public String getEnglish ()
  {
    return getText (CApp.DEFAULT_LOCALE);
  }

  @Override
  public String toString ()
  {
    return getEnglish ();
  }

  /**
   * Create a message from a text enum.
   *
   * @param aText
   *        The text. May not be <code>null</code>. If the text has arguments, single quotes in the
   *        text must be doubled (rule of <code>MessageFormat</code>).
   * @param aArgs
   *        The arguments of the text. They must be strings (use <code>Integer.toString</code> and
   *        the like for numbers - no boxing) or a {@link LocalizedMessage}, which is resolved in
   *        the locale of the text. May be empty.
   * @return The message. Never <code>null</code>.
   */
  @NonNull
  public static LocalizedMessage of (@NonNull final IHasDisplayTextWithArgs aText, @Nullable final Object... aArgs)
  {
    ValueEnforcer.notNull (aText, "Text");
    Object [] aRealArgs = null;
    if (aArgs != null && aArgs.length > 0)
    {
      aRealArgs = new Object [aArgs.length];
      for (int i = 0; i < aArgs.length; ++i)
      {
        final Object aArg = aArgs[i];
        if (aArg != null && !(aArg instanceof String) && !(aArg instanceof LocalizedMessage))
          throw new IllegalArgumentException ("Argument " +
                                              i +
                                              " of the text " +
                                              aText +
                                              " must be a String or a LocalizedMessage but is " +
                                              aArg.getClass ().getName ());
        // null is shown as "null", like MessageFormat does
        aRealArgs[i] = aArg == null ? "null" : aArg;
      }
    }
    return new LocalizedMessage (aText, aRealArgs, null);
  }

  /**
   * Create a message with a fixed text, that is shown as it is in every language.
   *
   * @param sText
   *        The text, for example of an exception. May be <code>null</code> which results in an
   *        empty text.
   * @return The message. Never <code>null</code>.
   */
  @NonNull
  public static LocalizedMessage plain (@Nullable final String sText)
  {
    return new LocalizedMessage (null, null, StringHelper.getNotNull (sText));
  }
}
