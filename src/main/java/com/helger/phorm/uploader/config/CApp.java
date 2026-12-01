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
package com.helger.phorm.uploader.config;

import java.util.List;
import java.util.Locale;

import org.jspecify.annotations.NonNull;

import com.helger.annotation.concurrent.Immutable;
import com.helger.annotation.style.CodingStyleguideUnaware;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsMap;
import com.helger.photon.security.CSecurity;
import com.helger.text.locale.LocaleCache;

/**
 * Contains application wide constants.
 *
 * @author Philip Helger
 */
@Immutable
public final class CApp
{
  public static final Locale DEFAULT_LOCALE = LocaleCache.getInstance ().getLocale ("en", "GB");
  /** The German locale, the second language of the user interface */
  public static final Locale LOCALE_DE = LocaleCache.getInstance ().getLocale ("de", "DE");

  private static final String APPLICATION_TITLE = "phorm uploader";

  // Security roles (see ADR 0002)
  public static final String ROLE_VIEWER_ID = "viewer";
  public static final String ROLE_VIEWER_NAME = "Viewer";
  public static final String ROLE_VIEWER_DESCRIPTION = "Browse the repositories";
  public static final ICommonsMap <String, String> ROLE_VIEWER_CUSTOMATTRS = null;
  public static final String ROLE_UPLOADER_ID = "uploader";
  public static final String ROLE_UPLOADER_NAME = "Uploader";
  public static final String ROLE_UPLOADER_DESCRIPTION = "Validate, upload, create VES and change the VES status";
  public static final ICommonsMap <String, String> ROLE_UPLOADER_CUSTOMATTRS = null;
  public static final String ROLE_PUBLISHER_ID = "publisher";
  public static final String ROLE_PUBLISHER_NAME = "Publisher";
  public static final String ROLE_PUBLISHER_DESCRIPTION = "Reload phorm after changes of the repositories";
  public static final ICommonsMap <String, String> ROLE_PUBLISHER_CUSTOMATTRS = null;
  public static final String ROLE_ADMIN_ID = "admin";
  public static final String ROLE_ADMIN_NAME = "Admin";
  public static final String ROLE_ADMIN_DESCRIPTION = "Users and settings";
  public static final ICommonsMap <String, String> ROLE_ADMIN_CUSTOMATTRS = null;

  /** Every user that may log in needs at least the viewer role */
  @CodingStyleguideUnaware
  public static final List <String> REQUIRED_ROLE_IDS_VIEWER = new CommonsArrayList <> (ROLE_VIEWER_ID).getAsUnmodifiable ();

  // User groups
  public static final String USERGROUP_ADMINISTRATORS_ID = CSecurity.USERGROUP_ADMINISTRATORS_ID;
  public static final String USERGROUP_ADMINISTRATORS_NAME = CSecurity.USERGROUP_ADMINISTRATORS_NAME;
  public static final String USERGROUP_ADMINISTRATORS_DESCRIPTION = null;
  public static final ICommonsMap <String, String> USERGROUP_ADMINISTRATORS_CUSTOMATTRS = null;
  public static final String USERGROUP_UPLOADERS_ID = "ugupload";
  public static final String USERGROUP_UPLOADERS_NAME = "Uploaders";
  public static final String USERGROUP_UPLOADERS_DESCRIPTION = null;
  public static final ICommonsMap <String, String> USERGROUP_UPLOADERS_CUSTOMATTRS = null;
  public static final String USERGROUP_PUBLISHERS_ID = "ugpublish";
  public static final String USERGROUP_PUBLISHERS_NAME = "Publishers";
  public static final String USERGROUP_PUBLISHERS_DESCRIPTION = null;
  public static final ICommonsMap <String, String> USERGROUP_PUBLISHERS_CUSTOMATTRS = null;
  public static final String USERGROUP_VIEWERS_ID = "ugview";
  public static final String USERGROUP_VIEWERS_NAME = "Viewers";
  public static final String USERGROUP_VIEWERS_DESCRIPTION = null;
  public static final ICommonsMap <String, String> USERGROUP_VIEWERS_CUSTOMATTRS = null;

  // Predefined administrator user
  public static final String USER_ADMINISTRATOR_ID = CSecurity.USER_ADMINISTRATOR_ID;
  public static final String USER_ADMINISTRATOR_LOGINNAME = CSecurity.USER_ADMINISTRATOR_EMAIL;
  public static final String USER_ADMINISTRATOR_EMAIL = CSecurity.USER_ADMINISTRATOR_EMAIL;
  public static final String USER_ADMINISTRATOR_PASSWORD = CSecurity.USER_ADMINISTRATOR_PASSWORD;
  public static final String USER_ADMINISTRATOR_FIRSTNAME = null;
  public static final String USER_ADMINISTRATOR_LASTNAME = CSecurity.USER_ADMINISTRATOR_NAME;
  public static final String USER_ADMINISTRATOR_DESCRIPTION = null;
  public static final Locale USER_ADMINISTRATOR_LOCALE = CApp.DEFAULT_LOCALE;
  public static final ICommonsMap <String, String> USER_ADMINISTRATOR_CUSTOMATTRS = null;

  private CApp ()
  {}

  @NonNull
  public static String getApplicationTitle ()
  {
    return APPLICATION_TITLE + (AppSettings.isTestVersion () ? " [TEST]" : "");
  }
}
