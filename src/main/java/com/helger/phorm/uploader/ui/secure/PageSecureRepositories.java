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
import com.helger.collection.commons.ICommonsList;
import com.helger.html.hc.html.forms.HCHiddenField;
import com.helger.html.hc.html.grouping.HCDiv;
import com.helger.html.hc.html.tabular.HCCol;
import com.helger.html.hc.html.tabular.HCRow;
import com.helger.html.hc.impl.HCNodeList;
import com.helger.phorm.uploader.config.CApp;
import com.helger.phorm.uploader.repo.ERepositoryAccess;
import com.helger.phorm.uploader.repo.RepositoryEntry;
import com.helger.phorm.uploader.repo.RepositoryLoadResult;
import com.helger.phorm.uploader.repo.RepositoryProbeResult;
import com.helger.phorm.uploader.repo.RepositoryRegistry;
import com.helger.phorm.uploader.text.ERepositoryText;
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
    super (sID, ERepositoryText.PAGE_NAME);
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
    final Locale aDisplayLocale = aWPEC.getDisplayLocale ();
    final RepositoryRegistry aRegistry = RepositoryRegistry.getInstance ();
    final boolean bIsAdmin = SecurityHelper.hasCurrentUserRole (CApp.ROLE_ADMIN_ID);

    // Reloading is only possible by POST and only for administrators
    if (aWPEC.hasAction (CPageParam.ACTION_PERFORM) && isPostWithValidNonce (aWPEC))
    {
      if (!bIsAdmin)
      {
        AuditHelper.onAuditExecuteFailure (AUDIT_RELOAD, "not-an-administrator");
        aNodeList.addChild (error (ERepositoryText.ERR_ONLY_ADMIN.getDisplayText (aDisplayLocale)));
      }
      else
      {
        final RepositoryLoadResult aNewResult = aRegistry.reload ();
        final int nOpen = aNewResult.getAllEntries ().getCount (RepositoryEntry::isOpen);
        final int nTotal = aNewResult.getAllEntries ().size ();
        if (aNewResult.getAllErrors ().isEmpty () && nOpen == nTotal)
        {
          AuditHelper.onAuditExecuteSuccess (AUDIT_RELOAD, Integer.toString (nTotal));
          aNodeList.addChild (success (ERepositoryText.OK_RELOADED.getDisplayTextWithArgs (aDisplayLocale,
                                                                                           String.valueOf (nTotal))));
        }
        else
        {
          AuditHelper.onAuditExecuteFailure (AUDIT_RELOAD, Integer.toString (nOpen), Integer.toString (nTotal));
          aNodeList.addChild (warn (ERepositoryText.WARN_RELOADED.getDisplayTextWithArgs (aDisplayLocale,
                                                                                          String.valueOf (nOpen),
                                                                                          String.valueOf (nTotal))));
        }
      }
    }

    // Probing only reads and is time limited - allowed for every user that can open this page
    if (aWPEC.hasAction (ACTION_PROBE) && isPostWithValidNonce (aWPEC))
    {
      final String sRepoID = aWPEC.params ().getAsStringTrimmed (PARAM_REPOSITORY);
      final RepositoryProbeResult aProbe = aRegistry.probe (sRepoID);
      if (aProbe == null)
        aNodeList.addChild (error (ERepositoryText.ERR_PROBE_UNKNOWN.getDisplayText (aDisplayLocale)));
      else
      {
        final String sProbeText = ERepositoryText.PROBE_RESULT.getDisplayTextWithArgs (aDisplayLocale,
                                                                                       sRepoID,
                                                                                       aProbe.getMessage (aDisplayLocale));
        aNodeList.addChild (aProbe.getReadable () == ERepositoryAccess.YES ? success (sProbeText) : warn (sProbeText));
      }
    }

    final RepositoryLoadResult aResult = aRegistry.getLoadResult ();

    if (!aResult.isConfigured ())
    {
      aNodeList.addChild (warn (divWithCode (aDisplayLocale,
                                             ERepositoryText.WARN_NOT_CONFIGURED,
                                             "phorm.uploader.repository.config")));
    }
    else
    {
      aNodeList.addChild (divWithCode (aDisplayLocale, ERepositoryText.CONFIG_FILE, aResult.getConfigFile ()));
      if (aResult.getAllErrors ().isNotEmpty ())
      {
        final HCDiv aErrors = new HCDiv ();
        _addTexts (aErrors, aResult.getAllErrors (aDisplayLocale));
        aNodeList.addChild (error (ERepositoryText.ERR_CONFIG_UNREADABLE.getDisplayText (aDisplayLocale)).addChild (aErrors));
      }
      else
        if (aResult.getAllEntries ().isEmpty ())
          aNodeList.addChild (warn (ERepositoryText.WARN_NO_REPOSITORIES.getDisplayText (aDisplayLocale)));
    }

    if (aResult.getAllEntries ().isNotEmpty ())
    {
      final BootstrapTable aTable = new BootstrapTable (HCCol.star (),
                                                        HCCol.star (),
                                                        HCCol.star (),
                                                        HCCol.star (),
                                                        HCCol.star (),
                                                        HCCol.star ());
      aTable.addHeaderRow ()
            .addCells (ERepositoryText.TH_ID.getDisplayText (aDisplayLocale),
                       ERepositoryText.TH_TYPE.getDisplayText (aDisplayLocale),
                       ERepositoryText.TH_LOCATION.getDisplayText (aDisplayLocale),
                       ERepositoryText.TH_READABLE.getDisplayText (aDisplayLocale),
                       ERepositoryText.TH_WRITABLE.getDisplayText (aDisplayLocale),
                       ERepositoryText.TH_MESSAGES.getDisplayText (aDisplayLocale));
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
          aReadable.addChild (aProbeResult.getReadable ().getDisplayText (aDisplayLocale) +
                              (aProbeResult.getReadable () == ERepositoryAccess.UNKNOWN ? "" : ERepositoryText.PROBED
                                                                                                                     .getDisplayText (aDisplayLocale)));
          aRow.addCell (aReadable);
        }
        else
          if (aEntry.isOpen () && aEntry.getReadable () == ERepositoryAccess.UNKNOWN)
          {
            final BootstrapForm aProbeForm = createFormSelfWithNonce (aWPEC);
            aProbeForm.addChild (new HCDiv ().addChild (aEntry.getReadable ().getDisplayText (aDisplayLocale)));
            aProbeForm.addChild (new HCHiddenField (CPageParam.PARAM_ACTION, ACTION_PROBE));
            aProbeForm.addChild (new HCHiddenField (PARAM_REPOSITORY, aEntry.getID ()));
            aProbeForm.addChild (new BootstrapSubmitButton ().addChild (ERepositoryText.BUTTON_PROBE.getDisplayText (aDisplayLocale)));
            aRow.addCell (aProbeForm);
          }
          else
            aRow.addCell (aEntry.getReadable ().getDisplayText (aDisplayLocale));

        // Writable: not configured is not an error
        String sWritable = aEntry.getWritable ().getDisplayText (aDisplayLocale);
        if (!aEntry.isWritableConfigured ())
          sWritable += ERepositoryText.READ_ONLY.getDisplayText (aDisplayLocale);
        aRow.addCell (sWritable);

        final HCDiv aMessages = new HCDiv ();
        if (aEntry.getAllErrors ().isNotEmpty ())
        {
          aMessages.addChild (new HCDiv ().addChild (ERepositoryText.NOT_AVAILABLE.getDisplayText (aDisplayLocale)));
          _addTexts (aMessages, aEntry.getAllErrors (aDisplayLocale));
        }
        _addTexts (aMessages, aEntry.getAllWarnings (aDisplayLocale));
        if (aProbeResult != null)
          aMessages.addChild (new HCDiv ().addChild (ERepositoryText.PROBE_LINE.getDisplayTextWithArgs (aDisplayLocale,
                                                                                                        aProbeResult.getMessage (aDisplayLocale))));
        aRow.addCell (aMessages);
      }
      aNodeList.addChild (aTable);
    }

    if (aResult.isConfigured ())
      aNodeList.addChild (p (ERepositoryText.READ_AT.getDisplayTextWithArgs (aDisplayLocale,
                                                                             aResult.getLoadDateTime ()
                                                                                    .format (DateTimeFormatter.ISO_LOCAL_DATE_TIME))));

    if (bIsAdmin)
    {
      final BootstrapForm aForm = createFormSelfWithNonce (aWPEC);
      final BootstrapButtonToolbar aToolbar = aForm.addAndReturnChild (new BootstrapButtonToolbar (aWPEC));
      aToolbar.addHiddenField (CPageParam.PARAM_ACTION, CPageParam.ACTION_PERFORM);
      aToolbar.addSubmitButton (ERepositoryText.BUTTON_RELOAD.getDisplayText (aDisplayLocale));
      aNodeList.addChild (aForm);
    }
  }
}
