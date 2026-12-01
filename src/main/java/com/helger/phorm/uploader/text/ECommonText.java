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
 * Texts that are used on several pages and in several services.<br>
 * Texts with arguments use the <code>MessageFormat</code> syntax, so single quotes must be doubled
 * (<code>''</code>) in these texts only.
 *
 * @author Philip Helger
 */
@Translatable
public enum ECommonText implements IHasDisplayTextWithArgs
{
  YES ("Ja", "Yes"),
  NO ("Nein", "No"),
  NONE ("Keine", "None"),
  FILE_TOO_LARGE ("Die Datei hat {0} Bytes, erlaubt sind höchstens {1} Bytes",
                  "The file has {0} bytes but at most {1} bytes are allowed"),
  FILE_NOT_READ ("Die Datei konnte nicht gelesen werden", "The file could not be read"),
  FILE_NO_EXTENSION ("Die Datei hat keine Dateiendung, daher gibt es keine Prüfung dafür",
                     "The file has no file extension, so there is no check for it");

  private final IMultilingualText m_aTP;

  ECommonText (@NonNull final String sDE, @NonNull final String sEN)
  {
    m_aTP = TextHelper.create_DE_EN (sDE, sEN);
  }

  @Nullable
  public String getDisplayText (@NonNull final Locale aContentLocale)
  {
    return DefaultTextResolver.getTextStatic (this, m_aTP, aContentLocale);
  }
}
