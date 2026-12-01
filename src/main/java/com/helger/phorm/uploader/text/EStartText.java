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

import com.helger.annotation.misc.Translatable;
import com.helger.text.IMultilingualText;
import com.helger.text.display.IHasDisplayTextWithArgs;
import com.helger.text.resolve.DefaultTextResolver;
import com.helger.text.util.TextHelper;

/**
 * Texts of the start page of the secure application.<br>
 * Texts with arguments use the <code>MessageFormat</code> syntax, so single quotes must be doubled
 * (<code>''</code>) in these texts only.
 *
 * @author Philip Helger
 */
@Translatable
public enum EStartText implements IHasDisplayTextWithArgs
{
  PAGE_NAME ("Start",
             "Start"),
  WARN_DEFAULT_PASSWORD_PRE ("Sie verwenden das Standardpasswort des Administrators. Bitte ",
                             "You are using the default password of the administrator. Please "),
  LINK_CHANGE_PASSWORD ("ändern Sie das Passwort",
                        "change the password"),
  WARN_DEFAULT_PASSWORD_POST (" jetzt.",
                              " now."),
  WELCOME ("Willkommen beim phorm-uploader. Dies ist die Startseite der gesicherten Anwendung.",
           "Welcome to the phorm-uploader. This is the start page of the secure application."),
  LINK_DETAILS ("Details",
                "details");

  private final IMultilingualText m_aTP;

  EStartText (@NonNull final String sDE, @NonNull final String sEN)
  {
    m_aTP = TextHelper.create_DE_EN (sDE, sEN);
  }

  @Nullable
  public String getDisplayText (@NonNull final Locale aContentLocale)
  {
    return DefaultTextResolver.getTextStatic (this, m_aTP, aContentLocale);
  }
}
