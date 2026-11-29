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
import com.helger.collection.commons.ICommonsList;
import com.helger.html.hc.html.forms.HCHiddenField;
import com.helger.html.hc.html.grouping.HCDiv;
import com.helger.html.hc.html.tabular.HCCol;
import com.helger.html.hc.html.tabular.HCRow;
import com.helger.html.hc.html.textlevel.HCCode;
import com.helger.html.hc.impl.HCNodeList;
import com.helger.http.EHttpMethod;
import com.helger.phorm.uploader.config.CApp;
import com.helger.phorm.uploader.repo.ERepositoryAccess;
import com.helger.phorm.uploader.repo.RepositoryEntry;
import com.helger.phorm.uploader.repo.RepositoryLoadResult;
import com.helger.phorm.uploader.repo.RepositoryProbeResult;
import com.helger.phorm.uploader.repo.RepositoryRegistry;
import com.helger.phorm.uploader.ui.AbstractAppWebPage;
import com.helger.photon.audit.AuditHelper;
import com.helger.photon.bootstrap5.button.BootstrapSubmitButton;
import com.helger.photon.bootstrap5.buttongroup.BootstrapButtonToolbar;
import com.helger.photon.bootstrap5.form.BootstrapForm;
import com.helger.photon.bootstrap5.table.BootstrapTable;
import com.helger.photon.security.util.SecurityHelper;
import com.helger.photon.uicore.css.CPageParam;
import com.helger.photon.uicore.page.WebPageExecutionContext;

/**
 * Shows all repositories of the repository configuration with their state. Administrators can read
 * the configuration again.
 *
 * @author Philip Helger
 */
public final class PageSecureRepositories extends AbstractAppWebPage
{
  /** The audit action of reloading the repository configuration */
  private static final String AUDIT_RELOAD = "repositories-reload";
  /** The action of probing a repository */
  static final String ACTION_PROBE = "probe";
  /** The request parameter with the ID of the repository to probe */
  static final String PARAM_REPOSITORY = "repo";

  public PageSecureRepositories (@NonNull @Nonempty final String sID)
  {
    super (sID, "Repositories");
  }

  private static void _addTexts (@NonNull final HCDiv aTarget, @NonNull final ICommonsList <String> aTexts)
  {
    for (final String sText : aTexts)
      aTarget.addChild (new HCDiv ().addChild (sText));
  }

  @Override
  protected void fillContent (@NonNull final WebPageExecutionContext aWPEC)
  {
    final HCNodeList aNodeList = aWPEC.getNodeList ();
    final RepositoryRegistry aRegistry = RepositoryRegistry.getInstance ();
    final boolean bIsAdmin = SecurityHelper.hasCurrentUserRole (CApp.ROLE_ADMIN_ID);

    // Reloading is only possible by POST and only for administrators
    if (aWPEC.hasAction (CPageParam.ACTION_PERFORM) &&
        aWPEC.getRequestScope ().getHttpMethod () == EHttpMethod.POST)
    {
      if (!bIsAdmin)
      {
        AuditHelper.onAuditExecuteFailure (AUDIT_RELOAD, "not-an-administrator");
        aNodeList.addChild (error ("Only administrators can reload the repository configuration."));
      }
      else
      {
        final RepositoryLoadResult aNewResult = aRegistry.reload ();
        final int nOpen = aNewResult.getAllEntries ().getCount (RepositoryEntry::isOpen);
        final int nTotal = aNewResult.getAllEntries ().size ();
        if (aNewResult.getAllErrors ().isEmpty () && nOpen == nTotal)
        {
          AuditHelper.onAuditExecuteSuccess (AUDIT_RELOAD, Integer.valueOf (nTotal));
          aNodeList.addChild (success ("The repository configuration was reloaded: " + nTotal + " repositories."));
        }
        else
        {
          AuditHelper.onAuditExecuteFailure (AUDIT_RELOAD, Integer.valueOf (nOpen), Integer.valueOf (nTotal));
          aNodeList.addChild (warn ("The repository configuration was reloaded but not everything is available: " +
                                    nOpen +
                                    " of " +
                                    nTotal +
                                    " repositories are open."));
        }
      }
    }

    // Probing only reads and is time limited - allowed for every user that can open this page
    if (aWPEC.hasAction (ACTION_PROBE) && aWPEC.getRequestScope ().getHttpMethod () == EHttpMethod.POST)
    {
      final String sRepoID = aWPEC.params ().getAsStringTrimmed (PARAM_REPOSITORY);
      final RepositoryProbeResult aProbe = aRegistry.probe (sRepoID);
      if (aProbe == null)
        aNodeList.addChild (error ("The repository to probe does not exist."));
      else
        aNodeList.addChild (aProbe.getReadable () == ERepositoryAccess.YES ? success ("Probe of repository '" +
                                                                                      sRepoID +
                                                                                      "': " +
                                                                                      aProbe.getMessage ())
                                                                           : warn ("Probe of repository '" +
                                                                                   sRepoID +
                                                                                   "': " +
                                                                                   aProbe.getMessage ()));
    }

    final RepositoryLoadResult aResult = aRegistry.getLoadResult ();

    if (!aResult.isConfigured ())
    {
      aNodeList.addChild (warn ("No repository configured. Set the configuration property ").addChild (new HCCode ().addChild ("phorm.uploader.repository.config"))
                                                                                          .addChild (" to the path of a ph-diver repository configuration file."));
    }
    else
    {
      aNodeList.addChild (p ("Repository configuration file: ").addChild (new HCCode ().addChild (aResult.getConfigFile ())));
      if (aResult.getAllErrors ().isNotEmpty ())
      {
        final HCDiv aErrors = new HCDiv ();
        _addTexts (aErrors, aResult.getAllErrors ());
        aNodeList.addChild (error ("The repository configuration could not be read.").addChild (aErrors));
      }
      else
        if (aResult.getAllEntries ().isEmpty ())
          aNodeList.addChild (warn ("The repository configuration file contains no repository."));
    }

    if (aResult.getAllEntries ().isNotEmpty ())
    {
      final BootstrapTable aTable = new BootstrapTable (HCCol.star (),
                                                        HCCol.star (),
                                                        HCCol.star (),
                                                        HCCol.star (),
                                                        HCCol.star (),
                                                        HCCol.star ());
      aTable.addHeaderRow ().addCells ("ID", "Type", "Location", "Readable", "Writable", "Messages");
      for (final RepositoryEntry aEntry : aResult.getAllEntries ())
      {
        final HCRow aRow = aTable.addBodyRow ();
        aRow.addCell (aEntry.getID ());
        aRow.addCell (aEntry.getType ());
        aRow.addCell (aEntry.getLocation () == null ? "" : aEntry.getLocation ());
        final RepositoryProbeResult aProbeResult = aRegistry.getProbeResult (aEntry.getID ());
        if (aProbeResult != null && aEntry.isOpen () && aEntry.getReadable () == ERepositoryAccess.UNKNOWN)
        {
          // Replace "Not verified" with the result of the probe
          final HCDiv aReadable = new HCDiv ();
          aReadable.addChild (aProbeResult.getReadable ().getDisplayText () +
                              (aProbeResult.getReadable () == ERepositoryAccess.UNKNOWN ? "" : " (probed)"));
          aRow.addCell (aReadable);
        }
        else
          if (aEntry.isOpen () && aEntry.getReadable () == ERepositoryAccess.UNKNOWN)
          {
            final BootstrapForm aProbeForm = getUIHandler ().createFormSelf (aWPEC);
            aProbeForm.addChild (new HCDiv ().addChild (aEntry.getReadable ().getDisplayText ()));
            aProbeForm.addChild (new HCHiddenField (CPageParam.PARAM_ACTION, ACTION_PROBE));
            aProbeForm.addChild (new HCHiddenField (PARAM_REPOSITORY, aEntry.getID ()));
            aProbeForm.addChild (new BootstrapSubmitButton ().addChild ("Probe"));
            aRow.addCell (aProbeForm);
          }
          else
            aRow.addCell (aEntry.getReadable ().getDisplayText ());

        // Writable: not configured is not an error
        String sWritable = aEntry.getWritable ().getDisplayText ();
        if (!aEntry.isWritableConfigured ())
          sWritable += " (read-only)";
        aRow.addCell (sWritable);

        final HCDiv aMessages = new HCDiv ();
        if (aEntry.getAllErrors ().isNotEmpty ())
        {
          aMessages.addChild (new HCDiv ().addChild ("Not available:"));
          _addTexts (aMessages, aEntry.getAllErrors ());
        }
        _addTexts (aMessages, aEntry.getAllWarnings ());
        if (aProbeResult != null)
          aMessages.addChild (new HCDiv ().addChild ("Probe: " + aProbeResult.getMessage ()));
        aRow.addCell (aMessages);
      }
      aNodeList.addChild (aTable);
    }

    if (aResult.isConfigured ())
      aNodeList.addChild (p ("Read at " + aResult.getLoadDateTime ().format (DateTimeFormatter.ISO_LOCAL_DATE_TIME)));

    if (bIsAdmin)
    {
      final BootstrapForm aForm = getUIHandler ().createFormSelf (aWPEC);
      final BootstrapButtonToolbar aToolbar = aForm.addAndReturnChild (new BootstrapButtonToolbar (aWPEC));
      aToolbar.addHiddenField (CPageParam.PARAM_ACTION, CPageParam.ACTION_PERFORM);
      aToolbar.addSubmitButton ("Reload the repository configuration");
      aNodeList.addChild (aForm);
    }
  }
}
