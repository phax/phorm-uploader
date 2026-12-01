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
import org.jspecify.annotations.Nullable;

import com.helger.annotation.concurrent.Immutable;
import com.helger.collection.commons.ICommonsList;
import com.helger.html.hc.html.forms.HCHiddenField;
import com.helger.html.hc.html.grouping.HCDiv;
import com.helger.html.hc.html.grouping.HCUL;
import com.helger.html.hc.impl.HCNodeList;
import com.helger.phorm.uploader.config.CApp;
import com.helger.phorm.uploader.phorm.PhormReloadResult;
import com.helger.phorm.uploader.phorm.PhormService;
import com.helger.phorm.uploader.text.EPhormText;
import com.helger.photon.bootstrap5.alert.BootstrapErrorBox;
import com.helger.photon.bootstrap5.alert.BootstrapInfoBox;
import com.helger.photon.bootstrap5.alert.BootstrapSuccessBox;
import com.helger.photon.bootstrap5.button.BootstrapSubmitButton;
import com.helger.photon.bootstrap5.form.BootstrapForm;
import com.helger.photon.security.login.LoggedInUserManager;
import com.helger.photon.security.util.SecurityHelper;
import com.helger.photon.uicore.css.CPageParam;
import com.helger.photon.uicore.page.WebPageCSRFHandler;
import com.helger.photon.uicore.page.WebPageExecutionContext;

/**
 * Shared parts of the pages that deal with phorm: the result of a reload and the reload block that
 * follows every successful commit.
 *
 * @author Philip Helger
 */
@Immutable
final class PhormUI
{
  /** The action of the phorm page that reloads phorm */
  static final String ACTION_RELOAD = "reload";

  private PhormUI ()
  {}

  private static void _addList (@NonNull final HCDiv aTarget,
                                @NonNull final String sTitle,
                                @NonNull final ICommonsList <String> aTexts)
  {
    if (aTexts.isNotEmpty ())
    {
      aTarget.addChild (new HCDiv ().addChild (sTitle));
      final HCUL aUL = new HCUL ();
      for (final String sText : aTexts)
        aUL.addItem (sText);
      aTarget.addChild (aUL);
    }
  }

  /**
   * Show the result of a reload of phorm in English: the message and the VESIDs that were added and
   * removed.
   *
   * @param aNodeList
   *        The node list to add to. May not be <code>null</code>.
   * @param aResult
   *        The result to show. May not be <code>null</code>.
   */
  static void showReloadResult (@NonNull final HCNodeList aNodeList, @NonNull final PhormReloadResult aResult)
  {
    showReloadResult (aNodeList, aResult, CApp.DEFAULT_LOCALE);
  }

  /**
   * Show the result of a reload of phorm: the message and the VESIDs that were added and removed.
   *
   * @param aNodeList
   *        The node list to add to. May not be <code>null</code>.
   * @param aResult
   *        The result to show. May not be <code>null</code>.
   * @param aDisplayLocale
   *        The locale to show the texts in. May not be <code>null</code>.
   */
  static void showReloadResult (@NonNull final HCNodeList aNodeList,
                                @NonNull final PhormReloadResult aResult,
                                @NonNull final Locale aDisplayLocale)
  {
    final HCDiv aBox = new HCDiv ().addChild (aResult.getMessage (aDisplayLocale));
    _addList (aBox, EPhormText.RELOAD_ADDED.getDisplayText (aDisplayLocale), aResult.getAllAdded ());
    _addList (aBox, EPhormText.RELOAD_REMOVED.getDisplayText (aDisplayLocale), aResult.getAllRemoved ());
    _addList (aBox, EPhormText.RELOAD_REPORTED.getDisplayText (aDisplayLocale), aResult.getAllErrors ());
    aNodeList.addChild (aResult.isSuccess () ? new BootstrapSuccessBox ().addChild (aBox) : new BootstrapErrorBox ()
                                                                                                                    .addChild (aBox));
  }

  /**
   * Add the part that follows a successful commit to a repository: if phorm reads the repository
   * and the application reloads automatically, phorm is reloaded now and the result is shown;
   * otherwise a button offers the reload.
   *
   * @param aNodeList
   *        The node list to add to. May not be <code>null</code>.
   * @param aWPEC
   *        The execution context. May not be <code>null</code>.
   * @param sRepoID
   *        The ID of the repository that was changed. May be <code>null</code>.
   */
  static void addReloadPart (@NonNull final HCNodeList aNodeList,
                             @NonNull final WebPageExecutionContext aWPEC,
                             @Nullable final String sRepoID)
  {
    final Locale aDisplayLocale = aWPEC.getDisplayLocale ();
    final PhormService aPhorm = PhormService.getInstance ();
    if (!aPhorm.isConfigured ())
    {
      aNodeList.addChild (new BootstrapInfoBox ().addChild (EPhormText.RELOAD_INFO_NOT_CONFIGURED.getDisplayText (aDisplayLocale)));
      return;
    }
    if (!aPhorm.isReloadPossible ())
    {
      aNodeList.addChild (new BootstrapInfoBox ().addChild (EPhormText.RELOAD_INFO_NO_ADMIN_TOKEN.getDisplayText (aDisplayLocale)));
      return;
    }
    if (!aPhorm.isPhormBacked (sRepoID))
    {
      aNodeList.addChild (new BootstrapInfoBox ().addChild (EPhormText.RELOAD_INFO_NOT_BACKED.getDisplayTextWithArgs (aDisplayLocale,
                                                                                                                      String.valueOf (sRepoID))));
      return;
    }
    if (aPhorm.isAutoReload ())
    {
      showReloadResult (aNodeList,
                        aPhorm.reload (LoggedInUserManager.getInstance ().getCurrentUserID (),
                                       "commit to repository " + sRepoID),
                        aDisplayLocale);
      return;
    }

    if (!SecurityHelper.hasCurrentUserRole (CApp.ROLE_PUBLISHER_ID))
    {
      aNodeList.addChild (new BootstrapInfoBox ().addChild (EPhormText.RELOAD_INFO_ASK_PUBLISHER.getDisplayText (aDisplayLocale)));
      return;
    }
    aNodeList.addChild (new BootstrapInfoBox ().addChild (EPhormText.RELOAD_INFO_NEEDED.getDisplayText (aDisplayLocale)));
    final BootstrapForm aForm = new BootstrapForm (aWPEC);
    aForm.setAction (aWPEC.getLinkToMenuItem (CMenuSecure.MENU_PHORM));
    // The nonce for the CSRF check, checked by the phorm page
    aForm.addChild (WebPageCSRFHandler.INSTANCE.createCSRFNonceField ());
    aForm.addChild (new HCHiddenField (CPageParam.PARAM_ACTION, ACTION_RELOAD));
    aForm.addChild (new BootstrapSubmitButton ().addChild (EPhormText.BUTTON_RELOAD_NOW.getDisplayText (aDisplayLocale)));
    aNodeList.addChild (aForm);
  }
}
