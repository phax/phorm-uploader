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
package com.helger.phorm.uploader.ui.secure;

import java.util.Locale;

import org.jspecify.annotations.NonNull;

import com.helger.annotation.Nonempty;
import com.helger.html.hc.html.textlevel.HCA;
import com.helger.html.hc.impl.HCNodeList;
import com.helger.html.hc.html.grouping.HCDiv;
import com.helger.phorm.uploader.config.CApp;
import com.helger.phorm.uploader.phorm.EPhormState;
import com.helger.phorm.uploader.phorm.PhormService;
import com.helger.phorm.uploader.phorm.PhormStatus;
import com.helger.phorm.uploader.text.EStartText;
import com.helger.phorm.uploader.ui.AbstractAppWebPage;
import com.helger.photon.security.mgr.PhotonSecurityManager;
import com.helger.photon.security.user.IUser;
import com.helger.photon.uicore.page.WebPageExecutionContext;

/**
 * The start page of the secure application.
 *
 * @author Philip Helger
 */
public final class PageSecureStart extends AbstractAppWebPage
{
  public PageSecureStart (@NonNull @Nonempty final String sID)
  {
    super (sID, EStartText.PAGE_NAME);
  }

  @Override
  protected void fillContent (@NonNull final WebPageExecutionContext aWPEC)
  {
    final HCNodeList aNodeList = aWPEC.getNodeList ();
    final Locale aDisplayLocale = aWPEC.getDisplayLocale ();

    // Warn as long as the predefined administrator still uses the default password
    final IUser aUser = aWPEC.getLoggedInUser ();
    if (aUser != null &&
        CApp.USER_ADMINISTRATOR_ID.equals (aUser.getID ()) &&
        PhotonSecurityManager.getUserMgr ()
                             .areUserIDAndPasswordValid (aUser.getID (), CApp.USER_ADMINISTRATOR_PASSWORD))
    {
      aNodeList.addChild (warn (EStartText.WARN_DEFAULT_PASSWORD_PRE.getDisplayText (aDisplayLocale)).addChild (new HCA (aWPEC.getLinkToMenuItem (CMenuSecure.MENU_ACCOUNT_CHANGE_PASSWORD)).addChild (EStartText.LINK_CHANGE_PASSWORD.getDisplayText (aDisplayLocale)))
                                                                                                     .addChild (EStartText.WARN_DEFAULT_PASSWORD_POST.getDisplayText (aDisplayLocale)));
    }
    aNodeList.addChild (p (EStartText.WELCOME.getDisplayText (aDisplayLocale)));

    // The state of phorm, if connected
    final PhormService aPhorm = PhormService.getInstance ();
    if (aPhorm.isConfigured ())
    {
      final PhormStatus aState = aPhorm.getCachedState ();
      final HCDiv aText = new HCDiv ().addChild ("phorm: " + aState.getState ().getDisplayText (aDisplayLocale) + " - ")
                                      .addChild (new HCA (aWPEC.getLinkToMenuItem (CMenuSecure.MENU_PHORM)).addChild (EStartText.LINK_DETAILS.getDisplayText (aDisplayLocale)));
      aNodeList.addChild (aState.getState ().isReady () ? success (aText) : aState.getState () == EPhormState.STARTING
                                                                                                                       ? warn (aText)
                                                                                                                       : error (aText));
    }
  }
}
