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

import org.jspecify.annotations.NonNull;

import com.helger.annotation.Nonempty;
import com.helger.html.hc.html.grouping.HCDiv;
import com.helger.html.hc.html.forms.HCHiddenField;
import com.helger.html.hc.html.tabular.HCCol;
import com.helger.html.hc.html.textlevel.HCCode;
import com.helger.html.hc.impl.HCNodeList;
import com.helger.http.EHttpMethod;
import com.helger.phorm.client.PhormRepository;
import com.helger.phorm.uploader.config.CApp;
import com.helger.phorm.uploader.phorm.EPhormState;
import com.helger.phorm.uploader.phorm.PhormReloadResult;
import com.helger.phorm.uploader.phorm.PhormService;
import com.helger.phorm.uploader.phorm.PhormStatus;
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
 * repositories, the last reload) and lets an uploader reload phorm.
 *
 * @author Philip Helger
 */
public final class PageSecurePhorm extends AbstractAppWebPage
{
  private static final String AUDIT_FORBIDDEN = "phorm-reload";

  public PageSecurePhorm (@NonNull @Nonempty final String sID)
  {
    super (sID, "phorm status");
  }

  private static String _format (final java.time.OffsetDateTime aDT)
  {
    return aDT.format (DateTimeFormatter.ISO_LOCAL_DATE_TIME);
  }

  @Override
  protected void fillContent (@NonNull final WebPageExecutionContext aWPEC)
  {
    final HCNodeList aNodeList = aWPEC.getNodeList ();
    final PhormService aPhorm = PhormService.getInstance ();
    final boolean bIsUploader = SecurityHelper.hasCurrentUserRole (CApp.ROLE_UPLOADER_ID);

    // Reloading is only possible by POST and for uploaders
    if (aWPEC.hasAction (PhormUI.ACTION_RELOAD) && aWPEC.getRequestScope ().getHttpMethod () == EHttpMethod.POST)
    {
      if (!bIsUploader)
      {
        AuditHelper.onAuditExecuteFailure (AUDIT_FORBIDDEN, "missing-role-uploader");
        aNodeList.addChild (error ("You need the role 'uploader' to reload phorm."));
      }
      else
        PhormUI.showReloadResult (aNodeList,
                                  aPhorm.reload (LoggedInUserManager.getInstance ().getCurrentUserID (),
                                                 "manual reload"));
    }

    final PhormStatus aStatus = aPhorm.getStatus ();
    final HCDiv aState = new HCDiv ().addChild (aStatus.getState ().getDisplayText () + ": " + aStatus.getMessage ());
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
      aTable.addHeaderRow ().addCells ("Property", "Value");
      aTable.addBodyRow ().addCells ("phorm URL", aPhorm.getBaseURL () == null ? "" : aPhorm.getBaseURL ());
      aTable.addBodyRow ()
            .addCells ("phorm version", aStatus.getServerVersion () == null ? "unknown" : aStatus.getServerVersion ());
      aTable.addBodyRow ()
            .addCells ("VESIDs (including deprecated)",
                       aStatus.getVESIDCount () < 0 ? "unknown" : Integer.toString (aStatus.getVESIDCount ()));
      aTable.addBodyRow ().addCells ("Admin API", aPhorm.isReloadPossible () ? "configured" : "not configured");
      aTable.addBodyRow ().addCells ("Reload after a commit", aPhorm.isAutoReload () ? "automatic" : "manual");
      aTable.addBodyRow ().addCells ("Checked at", _format (aStatus.getCheckedAt ()));
      aNodeList.addChild (aTable);

      aNodeList.addChild (new HCDiv ().addChild ("Repositories as phorm sees them:"));
      if (aStatus.hasRepositories ())
      {
        if (aStatus.getAllRepositories ().isEmpty ())
          aNodeList.addChild (warn ("phorm has loaded no external repository."));
        else
        {
          final BootstrapTable aRepos = new BootstrapTable (HCCol.star (), HCCol.star ());
          aRepos.addHeaderRow ().addCells ("ID", "VES");
          for (final PhormRepository aRepo : aStatus.getAllRepositories ())
            aRepos.addBodyRow ().addCells (aRepo.getID (), Long.toString (aRepo.getVESCount ()));
          aNodeList.addChild (aRepos);
        }
      }
      else
        aNodeList.addChild (info (aStatus.getRepositoriesMessage () == null ? "Not available" : aStatus.getRepositoriesMessage ()));

      final PhormReloadResult aLast = aPhorm.getLastReload ();
      if (aLast != null)
      {
        aNodeList.addChild (new HCDiv ().addChild ("Last reload by this application (" +
                                                   _format (aLast.getTime ()) +
                                                   (aLast.getUserID () == null ? "" : ", user " + aLast.getUserID ()) +
                                                   "):"));
        PhormUI.showReloadResult (aNodeList, aLast);
      }

      if (bIsUploader)
      {
        if (aPhorm.isReloadPossible ())
        {
          final BootstrapForm aForm = getUIHandler ().createFormSelf (aWPEC);
          aForm.addChild (new HCHiddenField (CPageParam.PARAM_ACTION, PhormUI.ACTION_RELOAD));
          aForm.addChild (new BootstrapSubmitButton ().addChild ("Reload phorm"));
          aNodeList.addChild (aForm);
          aNodeList.addChild (p ("phorm swaps to the newly loaded rules atomically; on any error it keeps its previous state."));
        }
        else
          aNodeList.addChild (info (new HCDiv ().addChild ("phorm cannot be reloaded from here: set ")
                                               .addChild (new HCCode ().addChild ("phorm.uploader.phorm.admin-token"))
                                               .addChild (" (matching phorm.api.admin.token on the phorm side).")));
      }
    }
    else
      aNodeList.addChild (p ("Set the configuration property ").addChild (new HCCode ().addChild ("phorm.uploader.phorm.url"))
                                                              .addChild (" to connect the uploader to phorm."));
  }
}
