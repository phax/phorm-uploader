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

import java.io.IOException;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.Nonempty;
import com.helger.base.string.StringHelper;
import com.helger.collection.commons.ICommonsList;
import com.helger.html.hc.html.forms.HCCheckBox;
import com.helger.html.hc.html.forms.HCEdit;
import com.helger.html.hc.html.forms.HCHiddenField;
import com.helger.html.hc.html.grouping.HCDiv;
import com.helger.html.hc.html.grouping.HCUL;
import com.helger.html.hc.html.tabular.HCCol;
import com.helger.html.hc.html.tabular.HCRow;
import com.helger.html.hc.html.textlevel.HCA;
import com.helger.html.hc.html.textlevel.HCCode;
import com.helger.html.hc.impl.HCNodeList;
import com.helger.http.EHttpMethod;
import com.helger.phorm.uploader.config.CApp;
import com.helger.phorm.uploader.repo.ERepositoryAccess;
import com.helger.phorm.uploader.repo.EVesStatusOutcome;
import com.helger.phorm.uploader.repo.RepositoryAccessException;
import com.helger.phorm.uploader.repo.RepositoryBrowseException;
import com.helger.phorm.uploader.repo.RepositoryBrowser;
import com.helger.phorm.uploader.repo.RepositoryEntry;
import com.helger.phorm.uploader.repo.RepositoryLoadResult;
import com.helger.phorm.uploader.repo.RepositoryRegistry;
import com.helger.phorm.uploader.repo.RepositoryVersionInfo;
import com.helger.phorm.uploader.repo.VesLatestInfo;
import com.helger.phorm.uploader.repo.VesStatusInfo;
import com.helger.phorm.uploader.repo.VesStatusResult;
import com.helger.phorm.uploader.repo.VesStatusService;
import com.helger.phorm.uploader.ui.AbstractAppWebPage;
import com.helger.photon.bootstrap5.button.BootstrapSubmitButton;
import com.helger.photon.bootstrap5.form.BootstrapForm;
import com.helger.photon.bootstrap5.form.BootstrapFormGroup;
import com.helger.photon.bootstrap5.table.BootstrapTable;
import com.helger.photon.bootstrap5.uictrls.ext.BootstrapFileUpload;
import com.helger.photon.core.form.RequestField;
import com.helger.photon.security.login.LoggedInUserManager;
import com.helger.photon.security.user.IUser;
import com.helger.photon.security.util.SecurityHelper;
import com.helger.photon.uicore.html.select.HCExtSelect;
import com.helger.photon.uicore.page.WebPageExecutionContext;
import com.helger.url.SimpleURL;
import com.helger.web.fileupload.IFileItem;

/**
 * The one page for everything that concerns the status of a VES: the current status, add-status,
 * deprecate, revert the deprecation, validity dates and the resolution of
 * <code>latest</code>, <code>latest-release</code> and <code>latest-active</code> (the CLI commands
 * <code>ves add-status</code>, <code>ves deprecate</code>, <code>ves undeprecate</code>,
 * <code>ves validity</code>, <code>ves latest*</code>). It only works on the VES of the selected
 * repository, never on built-in ones. Reading is possible for every user, changing needs the role
 * <code>uploader</code>, the repository must be writable and a change needs the explicit
 * confirmation of the user. A change is only executed by POST.
 *
 * @author Philip Helger
 */
public final class PageSecureVesStatus extends AbstractAppWebPage
{
  private static final String PARAM_REPO = "repo";
  private static final String PARAM_GROUP = "group";
  private static final String PARAM_ARTIFACT = "artifact";
  private static final String PARAM_VERSION = "version";
  private static final String PARAM_AT = "at";
  private static final String PARAM_REASON = "reason";
  private static final String PARAM_REPLACEMENT = "replacement";
  private static final String PARAM_FROM = "from";
  private static final String PARAM_TO = "to";
  private static final String PARAM_FILE = "file";
  private static final String PARAM_SHA256 = "sha256";
  private static final String PARAM_CONFIRM = "confirm";
  /** The name of the submit buttons of the operations */
  private static final String PARAM_DO = "do";
  private static final String DO_DEPRECATE = "deprecate";
  private static final String DO_UNDEPRECATE = "undeprecate";
  private static final String DO_VALIDITY = "validity";
  private static final String DO_ADD_STATUS = "add-status";

  public PageSecureVesStatus (@NonNull @Nonempty final String sID)
  {
    super (sID, "VES status");
  }

  @NonNull
  private static String _yesNo (final boolean b)
  {
    return b ? "Yes" : "No";
  }

  @NonNull
  private static String _format (@Nullable final OffsetDateTime aDT)
  {
    return aDT == null ? "-" : aDT.format (DateTimeFormatter.ISO_OFFSET_DATE_TIME);
  }

  @Nullable
  private static String _getAuthor ()
  {
    final IUser aUser = LoggedInUserManager.getInstance ().getCurrentUser ();
    return aUser == null ? null : aUser.getLoginName ();
  }

  @Nullable
  private OffsetDateTime _parseDateTime (@NonNull final HCNodeList aNodeList,
                                          @NonNull final String sLabel,
                                          @Nullable final String sValue,
                                          @NonNull final boolean [] aValid)
  {
    if (StringHelper.isEmpty (sValue))
      return null;
    try
    {
      return OffsetDateTime.parse (sValue);
    }
    catch (final DateTimeParseException ex)
    {
      aValid[0] = false;
      aNodeList.addChild (error ("The " +
                                 sLabel +
                                 " '" +
                                 sValue +
                                 "' is not a valid date and time with offset, e.g. 2026-12-31T23:59:59Z."));
      return null;
    }
  }

  private void _showResult (@NonNull final WebPageExecutionContext aWPEC,
                            @NonNull final HCNodeList aNodeList,
                            @NonNull final VesStatusResult aResult)
  {
    final HCDiv aBox = new HCDiv ();
    aBox.addChild (new HCDiv ().addChild (aResult.getOperation ().getDisplayText () +
                                          " - " +
                                          aResult.getOutcome ().getDisplayText () +
                                          ": " +
                                          aResult.getMessage ()));
    final ICommonsList <String> aDetails = aResult.getAllDetails ();
    if (aDetails.isNotEmpty ())
    {
      aBox.addChild (new HCDiv ().addChild ("Findings of the check:"));
      final HCUL aFindings = new HCUL ();
      for (final String sDetail : aDetails)
        aFindings.addItem (sDetail);
      aBox.addChild (aFindings);
    }
    aNodeList.addChild (aResult.isSuccess () ? success (aBox) : error (aBox));
    if (aResult.getOutcome () == EVesStatusOutcome.CHANGED)
      PhormUI.addReloadPart (aNodeList, aWPEC, aResult.getRepositoryID ());
  }

  private static void _addHidden (@NonNull final BootstrapForm aForm,
                                  @NonNull final RepositoryEntry aEntry,
                                  @Nullable final String sGroup,
                                  @Nullable final String sArtifact,
                                  @Nullable final String sVersion)
  {
    aForm.addChild (new HCHiddenField (PARAM_REPO, aEntry.getID ()));
    aForm.addChild (new HCHiddenField (PARAM_GROUP, StringHelper.getNotNull (sGroup)));
    aForm.addChild (new HCHiddenField (PARAM_ARTIFACT, StringHelper.getNotNull (sArtifact)));
    aForm.addChild (new HCHiddenField (PARAM_VERSION, StringHelper.getNotNull (sVersion)));
  }

  @NonNull
  private static BootstrapFormGroup _confirmGroup (@NonNull final String sConfirmText)
  {
    // Not bound to the request: the confirmation is never pre-selected, every operation needs its own
    return new BootstrapFormGroup ().setLabelMandatory ("Confirmation")
                                    .setCtrl (new HCCheckBox ().setName (PARAM_CONFIRM).setValue ("true"))
                                    .setHelpText (sConfirmText);
  }

  // ---------------------------------------------------------------------------------------------
  // Selection
  // ---------------------------------------------------------------------------------------------

  private void _showSelection (@NonNull final WebPageExecutionContext aWPEC,
                               @NonNull final HCNodeList aNodeList,
                               @NonNull final ICommonsList <RepositoryEntry> aOpen,
                               @NonNull final RepositoryEntry aEntry,
                               @Nullable final String sGroup,
                               @Nullable final String sArtifact,
                               @Nullable final String sVersion)
  {
    final HCExtSelect aRepoSelect = new HCExtSelect (new RequestField (PARAM_REPO, aEntry.getID ()));
    for (final RepositoryEntry aOne : aOpen)
      aRepoSelect.addOption (aOne.getID (), aOne.getID () + " (" + aOne.getType () + ")");

    final BootstrapForm aForm = aNodeList.addAndReturnChild (new BootstrapForm (aWPEC));
    aForm.addChild (new HCDiv ().addChild ("Select a VES of a repository. The VESID is ")
                                .addChild (new HCCode ().addChild ("groupID:artifactID:version"))
                                .addChild (". Built-in VES of phorm are not shown here: their status is not changed by this application."));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabel ("Repository").setCtrl (aRepoSelect));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabel ("Group ID")
                                                 .setCtrl (new HCEdit (new RequestField (PARAM_GROUP, sGroup))));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabel ("Artifact ID")
                                                 .setCtrl (new HCEdit (new RequestField (PARAM_ARTIFACT, sArtifact))));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabel ("Version")
                                                 .setCtrl (new HCEdit (new RequestField (PARAM_VERSION, sVersion)))
                                                 .setHelpText ("A static version; leave it empty to only resolve latest, latest-release and latest-active"));
    aForm.addChild (new BootstrapSubmitButton ().addChild ("Show"));
  }

  @NonNull
  private static SimpleURL _url (@NonNull final WebPageExecutionContext aWPEC, @NonNull final RepositoryEntry aEntry)
  {
    return aWPEC.getSelfHref ().add (PARAM_REPO, aEntry.getID ());
  }

  private void _showDrillDown (@NonNull final WebPageExecutionContext aWPEC,
                               @NonNull final HCNodeList aNodeList,
                               @NonNull final RepositoryEntry aEntry,
                               @Nullable final String sGroup,
                               @Nullable final String sArtifact) throws RepositoryAccessException
  {
    final RepositoryRegistry aRegistry = RepositoryRegistry.getInstance ();
    final String sRepoID = aEntry.getID ();
    if (!RepositoryBrowser.canEnumerate (aEntry))
    {
      aNodeList.addChild (info ("The repository '" +
                                sRepoID +
                                "' has no top-level table of contents, so groups and artifacts cannot be listed. Enter the group ID, the artifact ID and the version instead."));
      return;
    }

    final HCDiv aDiv = new HCDiv ();
    if (StringHelper.isEmpty (sGroup) || StringHelper.isEmpty (sArtifact))
    {
      final ICommonsList <String> aGroups;
      final ICommonsList <String> aArtifacts;
      if (StringHelper.isEmpty (sGroup))
      {
        aDiv.addChild (new HCDiv ().addChild ("Top level groups:"));
        aGroups = aRegistry.withReadAccess (sRepoID, RepositoryBrowser::getTopLevelGroups);
        aArtifacts = null;
      }
      else
      {
        aDiv.addChild (new HCDiv ().addChild ("Group ").addChild (new HCCode ().addChild (sGroup)).addChild (":"));
        aGroups = aRegistry.withReadAccess (sRepoID, e -> RepositoryBrowser.getSubGroups (e, sGroup));
        aArtifacts = aRegistry.withReadAccess (sRepoID, e -> RepositoryBrowser.getArtifacts (e, sGroup));
      }
      if (aGroups.isEmpty () && (aArtifacts == null || aArtifacts.isEmpty ()))
        aDiv.addChild (new HCDiv ().addChild ("Nothing found."));
      for (final String sSubGroup : aGroups)
        aDiv.addChild (new HCDiv ().addChild ("Group: ")
                                   .addChild (new HCA (_url (aWPEC, aEntry).add (PARAM_GROUP, sSubGroup)).addChild (sSubGroup)));
      if (aArtifacts != null)
        for (final String sOneArtifact : aArtifacts)
          aDiv.addChild (new HCDiv ().addChild ("Artifact: ")
                                     .addChild (new HCA (_url (aWPEC, aEntry).add (PARAM_GROUP, sGroup)
                                                                    .add (PARAM_ARTIFACT, sOneArtifact)).addChild (sOneArtifact)));
      if (StringHelper.isNotEmpty (sGroup))
        aDiv.addChild (new HCDiv ().addChild (new HCA (_url (aWPEC, aEntry)).addChild ("Back to the top level")));
      aNodeList.addChild (aDiv);
    }
  }

  private void _showVersions (@NonNull final WebPageExecutionContext aWPEC,
                              @NonNull final HCNodeList aNodeList,
                              @NonNull final RepositoryEntry aEntry,
                              @NonNull final String sGroup,
                              @NonNull final String sArtifact) throws RepositoryAccessException
  {
    final ICommonsList <RepositoryVersionInfo> aVersions = RepositoryRegistry.getInstance ()
                                                                             .withReadAccess (aEntry.getID (),
                                                                                              e -> RepositoryBrowser.getVersions (e,
                                                                                                                                  sGroup,
                                                                                                                                  sArtifact));
    if (aVersions.isEmpty ())
    {
      aNodeList.addChild (warn ("The repository contains no version of '" + sGroup + ":" + sArtifact + "'."));
      return;
    }
    aNodeList.addChild (new HCDiv ().addChild ("Versions of ")
                                    .addChild (new HCCode ().addChild (sGroup + ":" + sArtifact))
                                    .addChild (":"));
    final BootstrapTable aTable = new BootstrapTable (HCCol.star (), HCCol.star (), HCCol.star (), HCCol.star ());
    aTable.addHeaderRow ().addCells ("Coordinate", "Published", "Latest", "");
    for (final RepositoryVersionInfo aVersion : aVersions)
    {
      final HCRow aRow = aTable.addBodyRow ();
      aRow.addCell (new HCCode ().addChild (aVersion.getCoordinate ()));
      aRow.addCell (_format (aVersion.getPublishedDT ()));
      String sLatest = "";
      if (aVersion.isLatest ())
        sLatest = "latest";
      if (aVersion.isLatestRelease ())
        sLatest += (sLatest.isEmpty () ? "" : ", ") + "latest release";
      aRow.addCell (sLatest);
      aRow.addCell (new HCA (_url (aWPEC, aEntry).add (PARAM_GROUP, sGroup)
                                                 .add (PARAM_ARTIFACT, sArtifact)
                                                 .add (PARAM_VERSION, aVersion.getVersion ())).addChild ("Select"));
    }
    aNodeList.addChild (aTable);
  }

  // ---------------------------------------------------------------------------------------------
  // Latest
  // ---------------------------------------------------------------------------------------------

  private void _showLatest (@NonNull final WebPageExecutionContext aWPEC,
                            @NonNull final HCNodeList aNodeList,
                            @NonNull final VesStatusService aService,
                            @NonNull final RepositoryEntry aEntry,
                            @NonNull final String sGroup,
                            @NonNull final String sArtifact,
                            @Nullable final String sVersion) throws RepositoryAccessException
  {
    final String sAt = aWPEC.params ().getAsStringTrimmed (PARAM_AT);
    final boolean [] aValid = { true };
    final OffsetDateTime aAt = _parseDateTime (aNodeList, "time for latest-active", sAt, aValid);
    if (!aValid[0])
      return;

    final VesLatestInfo aInfo = aService.getLatest (aEntry.getID (), sGroup, sArtifact, aAt);
    aNodeList.addChild (new HCDiv ().addChild ("Resolution of ")
                                    .addChild (new HCCode ().addChild (sGroup + ":" + sArtifact))
                                    .addChild (" (like ")
                                    .addChild (new HCCode ().addChild ("ves latest"))
                                    .addChild (", ")
                                    .addChild (new HCCode ().addChild ("latest-release"))
                                    .addChild (", ")
                                    .addChild (new HCCode ().addChild ("latest-active"))
                                    .addChild (")"));
    final BootstrapTable aTable = new BootstrapTable (HCCol.star (), HCCol.star ());
    aTable.addBodyRow ().addCells ("latest (including SNAPSHOT versions)", _orNone (aInfo.getLatest ()));
    aTable.addBodyRow ().addCells ("latest-release (no SNAPSHOT versions)", _orNone (aInfo.getLatestRelease ()));
    aTable.addBodyRow ()
          .addCells ("latest-active at " + _format (aInfo.getCheckDateTime ()) + " (deprecated, not yet valid and expired versions are skipped; a version without status is active)",
                     _orNone (aInfo.getLatestActive ()));
    aNodeList.addChild (aTable);

    final BootstrapForm aForm = aNodeList.addAndReturnChild (new BootstrapForm (aWPEC));
    _addHidden (aForm, aEntry, sGroup, sArtifact, sVersion);
    aForm.addFormGroup (new BootstrapFormGroup ().setLabel ("Check time for latest-active")
                                                 .setCtrl (new HCEdit (new RequestField (PARAM_AT, sAt)))
                                                 .setHelpText ("Optional, e.g. 2026-06-01T00:00:00Z. Default: now"));
    aForm.addChild (new BootstrapSubmitButton ().addChild ("Resolve"));
  }

  @NonNull
  private static String _orNone (@Nullable final String s)
  {
    return s == null ? "none" : s;
  }

  // ---------------------------------------------------------------------------------------------
  // Status
  // ---------------------------------------------------------------------------------------------

  private void _showStatus (@NonNull final HCNodeList aNodeList, @NonNull final VesStatusInfo aInfo)
  {
    aNodeList.addChild (new HCDiv ().addChild ("Status of ").addChild (new HCCode ().addChild (aInfo.getVESID ())).addChild (":"));
    if (!aInfo.isVESExisting ())
    {
      aNodeList.addChild (warn ("The VES '" +
                                aInfo.getVESID () +
                                "' does not exist in the repository '" +
                                aInfo.getRepositoryID () +
                                "'. The status is only handled for VES of the selected repository, never for built-in ones."));
      return;
    }
    if (aInfo.getWarning () != null)
      aNodeList.addChild (warn (aInfo.getWarning ()));

    final BootstrapTable aTable = new BootstrapTable (HCCol.star (), HCCol.star ());
    aTable.addBodyRow ().addCells ("Repository", aInfo.getRepositoryID ());
    aTable.addBodyRow ().addCells ("VESID", aInfo.getVESID ());
    aTable.addBodyRow ().addCells ("Status file", aInfo.isStatusExisting () ? "Exists" : "None - the VES is active");
    aTable.addBodyRow ().addCells ("Deprecated", _yesNo (aInfo.isDeprecated ()));
    if (aInfo.isDeprecated ())
    {
      aTable.addBodyRow ()
            .addCells ("Deprecation reason",
                       StringHelper.isEmpty (aInfo.getDeprecationReason ()) ? "-" : aInfo.getDeprecationReason ());
      aTable.addBodyRow ()
            .addCells ("Replacement",
                       aInfo.getReplacementVESID () == null ? "-" : aInfo.getReplacementVESID ());
    }
    aTable.addBodyRow ().addCells ("Valid from", _format (aInfo.getValidFrom ()));
    aTable.addBodyRow ().addCells ("Valid to", _format (aInfo.getValidTo ()));
    aTable.addBodyRow ().addCells ("Status last modified", _format (aInfo.getStatusLastModified ()));
    aNodeList.addChild (aTable);

    final ICommonsList <VesStatusInfo.HistoryEntry> aHistory = aInfo.getAllHistory ();
    if (aHistory.isNotEmpty ())
    {
      aNodeList.addChild (new HCDiv ().addChild ("History:"));
      final BootstrapTable aHistoryTable = new BootstrapTable (HCCol.star (), HCCol.star (), HCCol.star ());
      aHistoryTable.addHeaderRow ().addCells ("Date and time", "Author", "Change");
      for (final VesStatusInfo.HistoryEntry aEntry : aHistory)
        aHistoryTable.addBodyRow ()
                     .addCells (_format (aEntry.getChangeDateTime ()),
                                StringHelper.getNotNull (aEntry.getAuthor (), "-"),
                                StringHelper.getNotNull (aEntry.getText (), "-"));
      aNodeList.addChild (aHistoryTable);
    }
  }

  // ---------------------------------------------------------------------------------------------
  // Operations
  // ---------------------------------------------------------------------------------------------

  private void _showActions (@NonNull final WebPageExecutionContext aWPEC,
                             @NonNull final HCNodeList aNodeList,
                             @NonNull final RepositoryEntry aEntry,
                             @NonNull final VesStatusInfo aInfo,
                             @NonNull final String sGroup,
                             @NonNull final String sArtifact,
                             @NonNull final String sVersion)
  {
    final String sVESID = aInfo.getVESID ();

    if (!aInfo.isDeprecated ())
    {
      final BootstrapForm aForm = getUIHandler ().createFormSelf (aWPEC);
      _addHidden (aForm, aEntry, sGroup, sArtifact, sVersion);
      aForm.addChild (new HCDiv ().addChild ("Deprecate this VES (like ").addChild (new HCCode ().addChild ("ves deprecate")).addChild (")."));
      aForm.addFormGroup (new BootstrapFormGroup ().setLabel ("Reason")
                                                   .setCtrl (new HCEdit (new RequestField (PARAM_REASON, ""))));
      aForm.addFormGroup (new BootstrapFormGroup ().setLabel ("Replacement")
                                                   .setCtrl (new HCEdit (new RequestField (PARAM_REPLACEMENT, "")))
                                                   .setHelpText ("Optional VESID of the VES that replaces this one; it must exist in this repository"));
      aForm.addFormGroup (_confirmGroup ("Tick to confirm: '" +
                                         sVESID +
                                         "' is marked as deprecated. A deprecated VES is no longer used as latest-active. The change can be reverted."));
      aForm.addChild (new BootstrapSubmitButton ().addChild ("Deprecate").setName (PARAM_DO).setValue (DO_DEPRECATE));
      aNodeList.addChild (aForm);
    }
    else
    {
      final BootstrapForm aForm = getUIHandler ().createFormSelf (aWPEC);
      _addHidden (aForm, aEntry, sGroup, sArtifact, sVersion);
      aForm.addChild (new HCDiv ().addChild ("Revert the deprecation of this VES (like ").addChild (new HCCode ().addChild ("ves undeprecate")).addChild ("). The deprecation reason and the replacement are removed."));
      aForm.addFormGroup (_confirmGroup ("Tick to confirm: the deprecation of '" + sVESID + "' is reverted."));
      aForm.addChild (new BootstrapSubmitButton ().addChild ("Revert deprecation")
                                                  .setName (PARAM_DO)
                                                  .setValue (DO_UNDEPRECATE));
      aNodeList.addChild (aForm);
    }

    {
      final BootstrapForm aForm = getUIHandler ().createFormSelf (aWPEC);
      _addHidden (aForm, aEntry, sGroup, sArtifact, sVersion);
      aForm.addChild (new HCDiv ().addChild ("Set the validity dates of this VES (like ").addChild (new HCCode ().addChild ("ves validity")).addChild ("). At least one date is required; a date that is left empty is not changed."));
      aForm.addFormGroup (new BootstrapFormGroup ().setLabel ("Valid from")
                                                   .setCtrl (new HCEdit (new RequestField (PARAM_FROM, "")))
                                                   .setHelpText ("e.g. 2026-01-01T00:00:00Z"));
      aForm.addFormGroup (new BootstrapFormGroup ().setLabel ("Valid to")
                                                   .setCtrl (new HCEdit (new RequestField (PARAM_TO, "")))
                                                   .setHelpText ("e.g. 2026-12-31T23:59:59Z"));
      aForm.addFormGroup (_confirmGroup ("Tick to confirm: the validity dates of '" + sVESID + "' are changed."));
      aForm.addChild (new BootstrapSubmitButton ().addChild ("Set validity").setName (PARAM_DO).setValue (DO_VALIDITY));
      aNodeList.addChild (aForm);
    }
  }

  private void _showAddStatusForm (@NonNull final WebPageExecutionContext aWPEC,
                                   @NonNull final HCNodeList aNodeList,
                                   @NonNull final VesStatusService aService,
                                   @NonNull final RepositoryEntry aEntry,
                                   @Nullable final String sGroup,
                                   @Nullable final String sArtifact,
                                   @Nullable final String sVersion)
  {
    final BootstrapForm aForm = getUIHandler ().createFormSelf (aWPEC);
    aForm.setEncTypeFileUpload ();
    _addHidden (aForm, aEntry, sGroup, sArtifact, sVersion);
    aForm.addChild (new HCDiv ().addChild ("Upload a status file for a VES that has no status yet (like ")
                                .addChild (new HCCode ().addChild ("ves add-status"))
                                .addChild ("). The VESID is taken from the file. To change an existing status use the operations for that VES: they keep its history. The maximum file size is " +
                                           aService.getMaxSize () +
                                           " bytes."));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabelMandatory ("Status file")
                                                 .setCtrl (new BootstrapFileUpload (PARAM_FILE,
                                                                                    aWPEC.getDisplayLocale ()).setCustomPlaceholder ("No file selected")));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabel ("Expected SHA-256")
                                                 .setCtrl (new HCEdit (new RequestField (PARAM_SHA256, "")))
                                                 .setHelpText ("Optional: the upload is refused if the file has a different hash value"));
    aForm.addFormGroup (_confirmGroup ("Tick to confirm that the status file is stored in the repository '" +
                                       aEntry.getID () +
                                       "'."));
    aForm.addChild (new BootstrapSubmitButton ().addChild ("Upload status")
                                                .setName (PARAM_DO)
                                                .setValue (DO_ADD_STATUS));
    aNodeList.addChild (aForm);
  }

  /**
   * Execute the operation of the request. Only called for a POST of a user with the role
   * "uploader".
   */
  private void _executeOperation (@NonNull final WebPageExecutionContext aWPEC,
                                  @NonNull final HCNodeList aNodeList,
                                  @NonNull final VesStatusService aService,
                                  @NonNull final String sDo,
                                  @NonNull final String sRepoID,
                                  @NonNull final String sVESID)
  {
    if (!aWPEC.params ().isCheckBoxCheckedNoHiddenField (PARAM_CONFIRM))
    {
      aNodeList.addChild (error ("The operation was not executed: please tick the confirmation."));
      return;
    }

    final String sAuthor = _getAuthor ();
    final VesStatusResult aResult;
    switch (sDo)
    {
      case DO_DEPRECATE:
        aResult = aService.deprecate (sRepoID,
                                      sVESID,
                                      aWPEC.params ().getAsStringTrimmed (PARAM_REASON),
                                      aWPEC.params ().getAsStringTrimmed (PARAM_REPLACEMENT),
                                      sAuthor);
        break;
      case DO_UNDEPRECATE:
        aResult = aService.revertDeprecation (sRepoID, sVESID, sAuthor);
        break;
      case DO_VALIDITY:
      {
        final boolean [] aValid = { true };
        final OffsetDateTime aFrom = _parseDateTime (aNodeList,
                                                     "start of the validity",
                                                     aWPEC.params ().getAsStringTrimmed (PARAM_FROM),
                                                     aValid);
        final OffsetDateTime aTo = _parseDateTime (aNodeList,
                                                   "end of the validity",
                                                   aWPEC.params ().getAsStringTrimmed (PARAM_TO),
                                                   aValid);
        if (!aValid[0])
          return;
        aResult = aService.setValidity (sRepoID, sVESID, aFrom, aTo, sAuthor);
        break;
      }
      case DO_ADD_STATUS:
      {
        final IFileItem aFile = aWPEC.params ().getAsFileItem (PARAM_FILE);
        if (aFile == null || StringHelper.isEmpty (aFile.getNameSecure ()))
        {
          aNodeList.addChild (error ("No file was received. Select a file - it may also be larger than the allowed " +
                                     aService.getMaxSize () +
                                     " bytes."));
          return;
        }
        aResult = aService.addStatus (sRepoID, aFile.getSize (), () -> {
          final byte [] aBytes = aFile.directGet ();
          if (aBytes == null)
            throw new IOException ("No content");
          return aBytes;
        }, aWPEC.params ().getAsStringTrimmed (PARAM_SHA256));
        break;
      }
      default:
        aNodeList.addChild (error ("Unknown operation."));
        return;
    }
    _showResult (aWPEC, aNodeList, aResult);
  }

  // ---------------------------------------------------------------------------------------------
  // Page
  // ---------------------------------------------------------------------------------------------

  @Override
  protected void fillContent (@NonNull final WebPageExecutionContext aWPEC)
  {
    final HCNodeList aNodeList = aWPEC.getNodeList ();
    final RepositoryLoadResult aLoadResult = RepositoryRegistry.getInstance ().getLoadResult ();
    final ICommonsList <RepositoryEntry> aOpen = aLoadResult.getAllEntries ().getAll (RepositoryEntry::isOpen);
    if (aOpen.isEmpty ())
    {
      aNodeList.addChild (warn ("No repository is available. See the page 'Repositories'."));
      return;
    }

    RepositoryEntry aEntry = aLoadResult.getEntryOfID (aWPEC.params ().getAsStringTrimmed (PARAM_REPO));
    if (aEntry == null || !aEntry.isOpen ())
      aEntry = aOpen.getFirstOrNull ();
    final String sGroup = aWPEC.params ().getAsStringTrimmed (PARAM_GROUP);
    final String sArtifact = aWPEC.params ().getAsStringTrimmed (PARAM_ARTIFACT);
    final String sVersion = aWPEC.params ().getAsStringTrimmed (PARAM_VERSION);
    final String sDo = aWPEC.params ().getAsStringTrimmed (PARAM_DO);
    final boolean bHasGA = StringHelper.isNotEmpty (sGroup) && StringHelper.isNotEmpty (sArtifact);
    final boolean bHasVESID = bHasGA && StringHelper.isNotEmpty (sVersion);
    final boolean bMayWrite = SecurityHelper.hasCurrentUserRole (CApp.ROLE_UPLOADER_ID);
    final boolean bRepoWritable = aEntry.getWritable () != ERepositoryAccess.NO;
    final VesStatusService aService = VesStatusService.createDefault ();

    // A change is only executed by POST, for a user with the role "uploader"
    if (StringHelper.isNotEmpty (sDo) && aWPEC.getRequestScope ().getHttpMethod () == EHttpMethod.POST)
    {
      if (!bMayWrite)
        aNodeList.addChild (error ("You need the role 'uploader' to change the status of a VES."));
      else
      {
        // The VESID of the operation: add-status takes it from the file
        _executeOperation (aWPEC, aNodeList, aService, sDo, aEntry.getID (), sGroup + ":" + sArtifact + ":" + sVersion);
      }
    }

    _showSelection (aWPEC, aNodeList, aOpen, aEntry, sGroup, sArtifact, sVersion);

    try
    {
      _showDrillDown (aWPEC, aNodeList, aEntry, sGroup, sArtifact);
      if (bHasGA)
      {
        if (!bHasVESID)
          _showVersions (aWPEC, aNodeList, aEntry, sGroup, sArtifact);
        _showLatest (aWPEC, aNodeList, aService, aEntry, sGroup, sArtifact, sVersion);
      }

      if (bHasVESID)
      {
        final VesStatusInfo aInfo = aService.readStatus (aEntry.getID (), sGroup + ":" + sArtifact + ":" + sVersion);
        _showStatus (aNodeList, aInfo);
        if (aInfo.isVESExisting ())
        {
          if (!bMayWrite)
            aNodeList.addChild (info ("You need the role 'uploader' to change the status of a VES."));
          else
            if (!bRepoWritable)
              aNodeList.addChild (info ("The repository '" +
                                        aEntry.getID () +
                                        "' is read-only: the status cannot be changed."));
            else
              _showActions (aWPEC, aNodeList, aEntry, aInfo, sGroup, sArtifact, sVersion);
        }
      }
    }
    catch (final RepositoryBrowseException | RepositoryAccessException | IllegalArgumentException ex)
    {
      aNodeList.addChild (error (ex.getMessage ()));
    }

    if (bMayWrite && bRepoWritable)
      _showAddStatusForm (aWPEC, aNodeList, aService, aEntry, sGroup, sArtifact, sVersion);
  }
}
