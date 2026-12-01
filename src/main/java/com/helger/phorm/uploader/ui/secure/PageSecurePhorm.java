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

import java.time.format.DateTimeFormatter;
import java.util.Locale;

import org.jspecify.annotations.NonNull;

import com.helger.annotation.Nonempty;
import com.helger.html.hc.html.grouping.HCDiv;
import com.helger.html.hc.html.forms.HCHiddenField;
import com.helger.html.hc.html.tabular.HCCol;
import com.helger.html.hc.impl.HCNodeList;
import com.helger.phorm.client.PhormRepository;
import com.helger.phorm.uploader.config.CApp;
import com.helger.phorm.uploader.phorm.EPhormState;
import com.helger.phorm.uploader.phorm.PhormReloadResult;
import com.helger.phorm.uploader.phorm.PhormService;
import com.helger.phorm.uploader.phorm.PhormStatus;
import com.helger.phorm.uploader.text.EPhormText;
import com.helger.phorm.uploader.ui.AbstractAppWebPage;
import com.helger.photon.audit.AuditHelper;
import com.helger.photon.bootstrap5.button.BootstrapSubmitButton;
import com.helger.photon.bootstrap5.form.BootstrapForm;
import com.helger.photon.bootstrap5.table.BootstrapTable;
import com.helger.photon.security.login.LoggedInUserManager;
import com.helger.photon.security.util.SecurityHelper;
import com.helger.photon.uicore.css.CPageParam;
import com.helger.photon.uicore.page.WebPageExecutionContext;

/**
 * Shows the state of the connected phorm instance (version, readiness, number of VES, its
 * repositories, the last reload) and lets a publisher reload phorm.
 *
 * @author Philip Helger
 */
public final class PageSecurePhorm extends AbstractAppWebPage
{
  private static final String AUDIT_FORBIDDEN = "phorm-reload";

  public PageSecurePhorm (@NonNull @Nonempty final String sID)
  {
    super (sID, EPhormText.PAGE_NAME);
  }

  private static String _format (final java.time.OffsetDateTime aDT)
  {
    return aDT.format (DateTimeFormatter.ISO_LOCAL_DATE_TIME);
  }

  @Override
  protected void fillContent (@NonNull final WebPageExecutionContext aWPEC)
  {
    final HCNodeList aNodeList = aWPEC.getNodeList ();
    final Locale aDisplayLocale = aWPEC.getDisplayLocale ();
    final PhormService aPhorm = PhormService.getInstance ();
    final boolean bIsPublisher = SecurityHelper.hasCurrentUserRole (CApp.ROLE_PUBLISHER_ID);

    // Reloading is only possible by POST and for publishers
    if (aWPEC.hasAction (PhormUI.ACTION_RELOAD) && isPostWithValidNonce (aWPEC))
    {
      if (!bIsPublisher)
      {
        AuditHelper.onAuditExecuteFailure (AUDIT_FORBIDDEN, "missing-role-publisher");
        aNodeList.addChild (error (EPhormText.ERR_ROLE_PUBLISHER.getDisplayText (aDisplayLocale)));
      }
      else
        PhormUI.showReloadResult (aNodeList,
                                  aPhorm.reload (LoggedInUserManager.getInstance ().getCurrentUserID (),
                                                 "manual reload"),
                                  aDisplayLocale);
    }

    final PhormStatus aStatus = aPhorm.getStatus ();
    final HCDiv aState = new HCDiv ().addChild (aStatus.getState ().getDisplayText (aDisplayLocale) +
                                                ": " +
                                                aStatus.getMessage (aDisplayLocale));
    switch (aStatus.getState ())
    {
      case READY:
        aNodeList.addChild (success (aState));
        break;
      case NOT_CONFIGURED:
        aNodeList.addChild (info (aState));
        break;
      case STARTING:
        aNodeList.addChild (warn (aState));
        break;
      default:
        aNodeList.addChild (error (aState));
        break;
    }

    if (aStatus.getState () != EPhormState.NOT_CONFIGURED)
    {
      final BootstrapTable aTable = new BootstrapTable (HCCol.star (), HCCol.star ());
      final String sUnknown = EPhormText.VAL_UNKNOWN.getDisplayText (aDisplayLocale);
      aTable.addHeaderRow ()
            .addCells (EPhormText.TH_PROPERTY.getDisplayText (aDisplayLocale),
                       EPhormText.TH_VALUE.getDisplayText (aDisplayLocale));
      aTable.addBodyRow ()
            .addCells (EPhormText.ROW_URL.getDisplayText (aDisplayLocale),
                       aPhorm.getBaseURL () == null ? "" : aPhorm.getBaseURL ());
      aTable.addBodyRow ()
            .addCells (EPhormText.ROW_VERSION.getDisplayText (aDisplayLocale),
                       aStatus.getServerVersion () == null ? sUnknown : aStatus.getServerVersion ());
      aTable.addBodyRow ()
            .addCells (EPhormText.ROW_VESIDS.getDisplayText (aDisplayLocale),
                       aStatus.getVESIDCount () < 0 ? sUnknown : Integer.toString (aStatus.getVESIDCount ()));
      aTable.addBodyRow ()
            .addCells (EPhormText.ROW_ADMIN_API.getDisplayText (aDisplayLocale),
                       (aPhorm.isReloadPossible () ? EPhormText.VAL_CONFIGURED : EPhormText.VAL_NOT_CONFIGURED)
                                                                                                               .getDisplayText (aDisplayLocale));
      aTable.addBodyRow ()
            .addCells (EPhormText.ROW_RELOAD_MODE.getDisplayText (aDisplayLocale),
                       (aPhorm.isAutoReload () ? EPhormText.VAL_AUTOMATIC : EPhormText.VAL_MANUAL).getDisplayText (
                                                                                                                   aDisplayLocale));
      aTable.addBodyRow ()
            .addCells (EPhormText.ROW_CHECKED_AT.getDisplayText (aDisplayLocale), _format (aStatus.getCheckedAt ()));
      aNodeList.addChild (aTable);

      aNodeList.addChild (new HCDiv ().addChild (EPhormText.REPOS_TITLE.getDisplayText (aDisplayLocale)));
      if (aStatus.hasRepositories ())
      {
        if (aStatus.getAllRepositories ().isEmpty ())
          aNodeList.addChild (warn (EPhormText.REPOS_NONE.getDisplayText (aDisplayLocale)));
        else
        {
          final BootstrapTable aRepos = new BootstrapTable (HCCol.star (), HCCol.star ());
          aRepos.addHeaderRow ()
                .addCells (EPhormText.TH_ID.getDisplayText (aDisplayLocale),
                           EPhormText.TH_VES.getDisplayText (aDisplayLocale));
          for (final PhormRepository aRepo : aStatus.getAllRepositories ())
            aRepos.addBodyRow ().addCells (aRepo.getID (), Long.toString (aRepo.getVESCount ()));
          aNodeList.addChild (aRepos);
        }
      }
      else
        aNodeList.addChild (info (aStatus.getRepositoriesMessage () == null ? EPhormText.NOT_AVAILABLE.getDisplayText (
                                                                                                                       aDisplayLocale)
                                                                            : aStatus.getRepositoriesMessage (aDisplayLocale)));

      final PhormReloadResult aLast = aPhorm.getLastReload ();
      if (aLast != null)
      {
        final String sLastTime = _format (aLast.getTime ());
        aNodeList.addChild (new HCDiv ().addChild (aLast.getUserID () == null ? EPhormText.LAST_RELOAD
                                                                                                      .getDisplayTextWithArgs (aDisplayLocale,
                                                                                                                               sLastTime)
                                                                              : EPhormText.LAST_RELOAD_USER.getDisplayTextWithArgs (aDisplayLocale,
                                                                                                                                    sLastTime,
                                                                                                                                    aLast.getUserID ())));
        PhormUI.showReloadResult (aNodeList, aLast, aDisplayLocale);
      }

      if (bIsPublisher)
      {
        if (aPhorm.isReloadPossible ())
        {
          final BootstrapForm aForm = createFormSelfWithNonce (aWPEC);
          aForm.addChild (new HCHiddenField (CPageParam.PARAM_ACTION, PhormUI.ACTION_RELOAD));
          aForm.addChild (new BootstrapSubmitButton ().addChild (EPhormText.BUTTON_RELOAD.getDisplayText (aDisplayLocale)));
          aNodeList.addChild (aForm);
          aNodeList.addChild (p (EPhormText.RELOAD_ATOMIC.getDisplayText (aDisplayLocale)));
        }
        else
          aNodeList.addChild (info (divWithCode (aDisplayLocale,
                                                 EPhormText.INFO_CANNOT_RELOAD,
                                                 "phorm.uploader.phorm.admin-token")));
      }
    }
    else
      aNodeList.addChild (divWithCode (aDisplayLocale, EPhormText.INFO_SET_URL, "phorm.uploader.phorm.url"));
  }
}
