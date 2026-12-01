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
import java.util.Locale;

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
import com.helger.phorm.uploader.text.ECommonText;
import com.helger.phorm.uploader.text.EVesStatusText;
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
import com.helger.text.display.IHasDisplayTextWithArgs;
import com.helger.url.SimpleURL;
import com.helger.web.fileupload.IFileItem;

/**
 * The one page for everything that concerns the status of a VES: the current status, add-status,
 * deprecate, revert the deprecation, validity dates and the resolution of <code>latest</code>,
 * <code>latest-release</code> and <code>latest-active</code> (the CLI commands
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
  /** The first of the marker characters of {@link #_divWithCodes} */
  private static final char CODE_MARKER_BASE = '\uE000';

  public PageSecureVesStatus (@NonNull @Nonempty final String sID)
  {
    super (sID, EVesStatusText.PAGE_NAME);
  }

  @NonNull
  private static String _yesNo (@NonNull final Locale aDisplayLocale, final boolean b)
  {
    return (b ? ECommonText.YES : ECommonText.NO).getDisplayText (aDisplayLocale);
  }

  /**
   * Like {@link #divWithCode} but with several codes: the arguments <code>{0}</code>,
   * <code>{1}</code> and so on of the text are shown as the codes.
   */
  @NonNull
  private static HCDiv _divWithCodes (@NonNull final Locale aDisplayLocale,
                                      @NonNull final IHasDisplayTextWithArgs aText,
                                      @NonNull final String... aCodes)
  {
    final Object [] aMarkers = new Object [aCodes.length];
    for (int i = 0; i < aCodes.length; ++i)
      aMarkers[i] = String.valueOf ((char) (CODE_MARKER_BASE + i));
    final String sResolved = aText.getDisplayTextWithArgs (aDisplayLocale, aMarkers);
    final HCDiv ret = new HCDiv ();
    final StringBuilder aSB = new StringBuilder ();
    for (final char c : sResolved.toCharArray ())
    {
      final int nIndex = c - CODE_MARKER_BASE;
      if (nIndex >= 0 && nIndex < aCodes.length)
      {
        if (aSB.length () > 0)
          ret.addChild (aSB.toString ());
        aSB.setLength (0);
        ret.addChild (new HCCode ().addChild (aCodes[nIndex]));
      }
      else
        aSB.append (c);
    }
    if (aSB.length () > 0)
      ret.addChild (aSB.toString ());
    return ret;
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
                                         @NonNull final Locale aDisplayLocale,
                                         @NonNull final EVesStatusText eLabel,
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
      aNodeList.addChild (error (EVesStatusText.ERR_DATETIME.getDisplayTextWithArgs (aDisplayLocale,
                                                                                     eLabel.getDisplayText (aDisplayLocale),
                                                                                     sValue)));
      return null;
    }
  }

  private void _showResult (@NonNull final WebPageExecutionContext aWPEC,
                            @NonNull final HCNodeList aNodeList,
                            @NonNull final VesStatusResult aResult)
  {
    final Locale aDisplayLocale = aWPEC.getDisplayLocale ();
    final HCDiv aBox = new HCDiv ();
    aBox.addChild (new HCDiv ().addChild (aResult.getOperation ().getDisplayText (aDisplayLocale) +
                                          " - " +
                                          aResult.getOutcome ().getDisplayText (aDisplayLocale) +
                                          ": " +
                                          aResult.getMessage (aDisplayLocale)));
    final ICommonsList <String> aDetails = aResult.getAllDetails ();
    if (aDetails.isNotEmpty ())
    {
      aBox.addChild (new HCDiv ().addChild (EVesStatusText.FINDINGS.getDisplayText (aDisplayLocale)));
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
  private static BootstrapFormGroup _confirmGroup (@NonNull final Locale aDisplayLocale,
                                                   @NonNull final String sConfirmText)
  {
    // Not bound to the request: the confirmation is never pre-selected, every operation needs its
    // own
    return new BootstrapFormGroup ().setLabelMandatory (EVesStatusText.LABEL_CONFIRMATION.getDisplayText (aDisplayLocale))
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
    final Locale aDisplayLocale = aWPEC.getDisplayLocale ();
    final HCExtSelect aRepoSelect = new HCExtSelect (new RequestField (PARAM_REPO, aEntry.getID ()));
    for (final RepositoryEntry aOne : aOpen)
      aRepoSelect.addOption (aOne.getID (), aOne.getID () + " (" + aOne.getType () + ")");

    final BootstrapForm aForm = aNodeList.addAndReturnChild (new BootstrapForm (aWPEC));
    aForm.addChild (divWithCode (aDisplayLocale, EVesStatusText.INTRO_SELECT, "groupID:artifactID:version"));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabel (EVesStatusText.LABEL_REPOSITORY.getDisplayText (aDisplayLocale))
                                                 .setCtrl (aRepoSelect));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabel (EVesStatusText.LABEL_GROUP_ID.getDisplayText (aDisplayLocale))
                                                 .setCtrl (new HCEdit (new RequestField (PARAM_GROUP, sGroup))));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabel (EVesStatusText.LABEL_ARTIFACT_ID.getDisplayText (aDisplayLocale))
                                                 .setCtrl (new HCEdit (new RequestField (PARAM_ARTIFACT, sArtifact))));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabel (EVesStatusText.LABEL_VERSION.getDisplayText (aDisplayLocale))
                                                 .setCtrl (new HCEdit (new RequestField (PARAM_VERSION, sVersion)))
                                                 .setHelpText (EVesStatusText.HELP_VERSION.getDisplayText (aDisplayLocale)));
    aForm.addChild (new BootstrapSubmitButton ().addChild (EVesStatusText.BUTTON_SHOW.getDisplayText (aDisplayLocale)));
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
    final Locale aDisplayLocale = aWPEC.getDisplayLocale ();
    final RepositoryRegistry aRegistry = RepositoryRegistry.getInstance ();
    final String sRepoID = aEntry.getID ();
    if (!RepositoryBrowser.canEnumerate (aEntry))
    {
      aNodeList.addChild (info (EVesStatusText.INFO_NO_TOC.getDisplayTextWithArgs (aDisplayLocale, sRepoID)));
      return;
    }

    final HCDiv aDiv = new HCDiv ();
    if (StringHelper.isEmpty (sGroup) || StringHelper.isEmpty (sArtifact))
    {
      final ICommonsList <String> aGroups;
      final ICommonsList <String> aArtifacts;
      if (StringHelper.isEmpty (sGroup))
      {
        aDiv.addChild (new HCDiv ().addChild (EVesStatusText.TOP_LEVEL_GROUPS.getDisplayText (aDisplayLocale)));
        aGroups = aRegistry.withReadAccess (sRepoID, RepositoryBrowser::getTopLevelGroups);
        aArtifacts = null;
      }
      else
      {
        aDiv.addChild (divWithCode (aDisplayLocale, EVesStatusText.GROUP_HEADER, sGroup));
        aGroups = aRegistry.withReadAccess (sRepoID, e -> RepositoryBrowser.getSubGroups (e, sGroup));
        aArtifacts = aRegistry.withReadAccess (sRepoID, e -> RepositoryBrowser.getArtifacts (e, sGroup));
      }
      if (aGroups.isEmpty () && (aArtifacts == null || aArtifacts.isEmpty ()))
        aDiv.addChild (new HCDiv ().addChild (EVesStatusText.NOTHING_FOUND.getDisplayText (aDisplayLocale)));
      for (final String sSubGroup : aGroups)
        aDiv.addChild (new HCDiv ().addChild (EVesStatusText.GROUP_PREFIX.getDisplayText (aDisplayLocale))
                                   .addChild (new HCA (_url (aWPEC, aEntry).add (PARAM_GROUP, sSubGroup)).addChild (
                                                                                                                    sSubGroup)));
      if (aArtifacts != null)
        for (final String sOneArtifact : aArtifacts)
          aDiv.addChild (new HCDiv ().addChild (EVesStatusText.ARTIFACT_PREFIX.getDisplayText (aDisplayLocale))
                                     .addChild (new HCA (_url (aWPEC, aEntry).add (PARAM_GROUP, sGroup)
                                                                             .add (PARAM_ARTIFACT, sOneArtifact))
                                                                                                                 .addChild (sOneArtifact)));
      if (StringHelper.isNotEmpty (sGroup))
        aDiv.addChild (new HCDiv ().addChild (new HCA (_url (aWPEC, aEntry)).addChild (EVesStatusText.BACK_TO_TOP
                                                                                                                 .getDisplayText (aDisplayLocale))));
      aNodeList.addChild (aDiv);
    }
  }

  private void _showVersions (@NonNull final WebPageExecutionContext aWPEC,
                              @NonNull final HCNodeList aNodeList,
                              @NonNull final RepositoryEntry aEntry,
                              @NonNull final String sGroup,
                              @NonNull final String sArtifact) throws RepositoryAccessException
  {
    final Locale aDisplayLocale = aWPEC.getDisplayLocale ();
    final ICommonsList <RepositoryVersionInfo> aVersions = RepositoryRegistry.getInstance ()
                                                                             .withReadAccess (aEntry.getID (),
                                                                                              e -> RepositoryBrowser.getVersions (e,
                                                                                                                                  sGroup,
                                                                                                                                  sArtifact));
    if (aVersions.isEmpty ())
    {
      aNodeList.addChild (warn (EVesStatusText.WARN_NO_VERSION.getDisplayTextWithArgs (aDisplayLocale,
                                                                                       sGroup + ":" + sArtifact)));
      return;
    }
    aNodeList.addChild (divWithCode (aDisplayLocale, EVesStatusText.VERSIONS_OF, sGroup + ":" + sArtifact));
    final BootstrapTable aTable = new BootstrapTable (HCCol.star (), HCCol.star (), HCCol.star (), HCCol.star ());
    aTable.addHeaderRow ()
          .addCells (EVesStatusText.TH_COORDINATE.getDisplayText (aDisplayLocale),
                     EVesStatusText.TH_PUBLISHED.getDisplayText (aDisplayLocale),
                     EVesStatusText.TH_LATEST.getDisplayText (aDisplayLocale),
                     "");
    for (final RepositoryVersionInfo aVersion : aVersions)
    {
      final HCRow aRow = aTable.addBodyRow ();
      aRow.addCell (new HCCode ().addChild (aVersion.getCoordinate ()));
      aRow.addCell (_format (aVersion.getPublishedDT ()));
      String sLatest = "";
      if (aVersion.isLatest ())
        sLatest = EVesStatusText.VAL_LATEST.getDisplayText (aDisplayLocale);
      if (aVersion.isLatestRelease ())
        sLatest += (sLatest.isEmpty () ? "" : ", ") + EVesStatusText.VAL_LATEST_RELEASE.getDisplayText (aDisplayLocale);
      aRow.addCell (sLatest);
      aRow.addCell (new HCA (_url (aWPEC, aEntry).add (PARAM_GROUP, sGroup)
                                                 .add (PARAM_ARTIFACT, sArtifact)
                                                 .add (PARAM_VERSION, aVersion.getVersion ())).addChild (
                                                                                                         EVesStatusText.LINK_SELECT.getDisplayText (aDisplayLocale)));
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
    final Locale aDisplayLocale = aWPEC.getDisplayLocale ();
    final String sAt = aWPEC.params ().getAsStringTrimmed (PARAM_AT);
    final boolean [] aValid = { true };
    final OffsetDateTime aAt = _parseDateTime (aNodeList, aDisplayLocale, EVesStatusText.DT_LATEST_ACTIVE, sAt, aValid);
    if (!aValid[0])
      return;

    final VesLatestInfo aInfo = aService.getLatest (aEntry.getID (), sGroup, sArtifact, aAt);
    aNodeList.addChild (_divWithCodes (aDisplayLocale,
                                       EVesStatusText.RESOLUTION,
                                       sGroup + ":" + sArtifact,
                                       "ves latest",
                                       "latest-release",
                                       "latest-active"));
    final BootstrapTable aTable = new BootstrapTable (HCCol.star (), HCCol.star ());
    aTable.addBodyRow ()
          .addCells (EVesStatusText.ROW_LATEST.getDisplayText (aDisplayLocale),
                     _orNone (aDisplayLocale, aInfo.getLatest ()));
    aTable.addBodyRow ()
          .addCells (EVesStatusText.ROW_LATEST_RELEASE.getDisplayText (aDisplayLocale),
                     _orNone (aDisplayLocale, aInfo.getLatestRelease ()));
    aTable.addBodyRow ()
          .addCells (EVesStatusText.ROW_LATEST_ACTIVE.getDisplayTextWithArgs (aDisplayLocale,
                                                                              _format (aInfo.getCheckDateTime ())),
                     _orNone (aDisplayLocale, aInfo.getLatestActive ()));
    aNodeList.addChild (aTable);

    final BootstrapForm aForm = aNodeList.addAndReturnChild (new BootstrapForm (aWPEC));
    _addHidden (aForm, aEntry, sGroup, sArtifact, sVersion);
    aForm.addFormGroup (new BootstrapFormGroup ().setLabel (EVesStatusText.LABEL_CHECK_TIME.getDisplayText (aDisplayLocale))
                                                 .setCtrl (new HCEdit (new RequestField (PARAM_AT, sAt)))
                                                 .setHelpText (EVesStatusText.HELP_CHECK_TIME.getDisplayText (aDisplayLocale)));
    aForm.addChild (new BootstrapSubmitButton ().addChild (EVesStatusText.BUTTON_RESOLVE.getDisplayText (aDisplayLocale)));
  }

  @NonNull
  private static String _orNone (@NonNull final Locale aDisplayLocale, @Nullable final String s)
  {
    return s == null ? EVesStatusText.VAL_NONE.getDisplayText (aDisplayLocale) : s;
  }

  // ---------------------------------------------------------------------------------------------
  // Status
  // ---------------------------------------------------------------------------------------------

  private void _showStatus (@NonNull final Locale aDisplayLocale,
                            @NonNull final HCNodeList aNodeList,
                            @NonNull final VesStatusInfo aInfo)
  {
    aNodeList.addChild (divWithCode (aDisplayLocale, EVesStatusText.STATUS_OF, aInfo.getVESID ()));
    if (!aInfo.isVESExisting ())
    {
      aNodeList.addChild (warn (EVesStatusText.WARN_VES_NOT_FOUND.getDisplayTextWithArgs (aDisplayLocale,
                                                                                          aInfo.getVESID (),
                                                                                          aInfo.getRepositoryID ())));
      return;
    }
    if (aInfo.getWarning () != null)
      aNodeList.addChild (warn (aInfo.getWarning (aDisplayLocale)));

    final BootstrapTable aTable = new BootstrapTable (HCCol.star (), HCCol.star ());
    aTable.addBodyRow ()
          .addCells (EVesStatusText.LABEL_REPOSITORY.getDisplayText (aDisplayLocale), aInfo.getRepositoryID ());
    aTable.addBodyRow ().addCells (EVesStatusText.ROW_VESID.getDisplayText (aDisplayLocale), aInfo.getVESID ());
    aTable.addBodyRow ()
          .addCells (EVesStatusText.ROW_STATUS_FILE.getDisplayText (aDisplayLocale),
                     (aInfo.isStatusExisting () ? EVesStatusText.VAL_STATUS_EXISTS : EVesStatusText.VAL_STATUS_NONE)
                                                                                                                    .getDisplayText (aDisplayLocale));
    aTable.addBodyRow ()
          .addCells (EVesStatusText.ROW_DEPRECATED.getDisplayText (aDisplayLocale),
                     _yesNo (aDisplayLocale, aInfo.isDeprecated ()));
    if (aInfo.isDeprecated ())
    {
      aTable.addBodyRow ()
            .addCells (EVesStatusText.ROW_DEPRECATION_REASON.getDisplayText (aDisplayLocale),
                       StringHelper.isEmpty (aInfo.getDeprecationReason ()) ? "-" : aInfo.getDeprecationReason ());
      aTable.addBodyRow ()
            .addCells (EVesStatusText.ROW_REPLACEMENT.getDisplayText (aDisplayLocale),
                       aInfo.getReplacementVESID () == null ? "-" : aInfo.getReplacementVESID ());
    }
    aTable.addBodyRow ()
          .addCells (EVesStatusText.ROW_VALID_FROM.getDisplayText (aDisplayLocale), _format (aInfo.getValidFrom ()));
    aTable.addBodyRow ()
          .addCells (EVesStatusText.ROW_VALID_TO.getDisplayText (aDisplayLocale), _format (aInfo.getValidTo ()));
    aTable.addBodyRow ()
          .addCells (EVesStatusText.ROW_LAST_MODIFIED.getDisplayText (aDisplayLocale),
                     _format (aInfo.getStatusLastModified ()));
    aNodeList.addChild (aTable);

    final ICommonsList <VesStatusInfo.HistoryEntry> aHistory = aInfo.getAllHistory ();
    if (aHistory.isNotEmpty ())
    {
      aNodeList.addChild (new HCDiv ().addChild (EVesStatusText.HISTORY.getDisplayText (aDisplayLocale)));
      final BootstrapTable aHistoryTable = new BootstrapTable (HCCol.star (), HCCol.star (), HCCol.star ());
      aHistoryTable.addHeaderRow ()
                   .addCells (EVesStatusText.TH_DATETIME.getDisplayText (aDisplayLocale),
                              EVesStatusText.TH_AUTHOR.getDisplayText (aDisplayLocale),
                              EVesStatusText.TH_CHANGE.getDisplayText (aDisplayLocale));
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
    final Locale aDisplayLocale = aWPEC.getDisplayLocale ();
    final String sVESID = aInfo.getVESID ();

    if (!aInfo.isDeprecated ())
    {
      final BootstrapForm aForm = createFormSelfWithNonce (aWPEC);
      _addHidden (aForm, aEntry, sGroup, sArtifact, sVersion);
      aForm.addChild (divWithCode (aDisplayLocale, EVesStatusText.DEPRECATE_INTRO, "ves deprecate"));
      aForm.addFormGroup (new BootstrapFormGroup ().setLabel (EVesStatusText.LABEL_REASON.getDisplayText (aDisplayLocale))
                                                   .setCtrl (new HCEdit (new RequestField (PARAM_REASON, ""))));
      aForm.addFormGroup (new BootstrapFormGroup ().setLabel (EVesStatusText.ROW_REPLACEMENT.getDisplayText (aDisplayLocale))
                                                   .setCtrl (new HCEdit (new RequestField (PARAM_REPLACEMENT, "")))
                                                   .setHelpText (EVesStatusText.HELP_REPLACEMENT.getDisplayText (aDisplayLocale)));
      aForm.addFormGroup (_confirmGroup (aDisplayLocale,
                                         EVesStatusText.CONFIRM_DEPRECATE.getDisplayTextWithArgs (aDisplayLocale,
                                                                                                  sVESID)));
      aForm.addChild (new BootstrapSubmitButton ().addChild (EVesStatusText.BUTTON_DEPRECATE.getDisplayText (aDisplayLocale))
                                                  .setName (PARAM_DO)
                                                  .setValue (DO_DEPRECATE));
      aNodeList.addChild (aForm);
    }
    else
    {
      final BootstrapForm aForm = createFormSelfWithNonce (aWPEC);
      _addHidden (aForm, aEntry, sGroup, sArtifact, sVersion);
      aForm.addChild (divWithCode (aDisplayLocale, EVesStatusText.UNDEPRECATE_INTRO, "ves undeprecate"));
      aForm.addFormGroup (_confirmGroup (aDisplayLocale,
                                         EVesStatusText.CONFIRM_UNDEPRECATE.getDisplayTextWithArgs (aDisplayLocale,
                                                                                                    sVESID)));
      aForm.addChild (new BootstrapSubmitButton ().addChild (EVesStatusText.BUTTON_UNDEPRECATE.getDisplayText (aDisplayLocale))
                                                  .setName (PARAM_DO)
                                                  .setValue (DO_UNDEPRECATE));
      aNodeList.addChild (aForm);
    }

    {
      final BootstrapForm aForm = createFormSelfWithNonce (aWPEC);
      _addHidden (aForm, aEntry, sGroup, sArtifact, sVersion);
      aForm.addChild (divWithCode (aDisplayLocale, EVesStatusText.VALIDITY_INTRO, "ves validity"));
      aForm.addFormGroup (new BootstrapFormGroup ().setLabel (EVesStatusText.ROW_VALID_FROM.getDisplayText (aDisplayLocale))
                                                   .setCtrl (new HCEdit (new RequestField (PARAM_FROM, "")))
                                                   .setHelpText (EVesStatusText.HELP_VALID_FROM.getDisplayText (aDisplayLocale)));
      aForm.addFormGroup (new BootstrapFormGroup ().setLabel (EVesStatusText.ROW_VALID_TO.getDisplayText (aDisplayLocale))
                                                   .setCtrl (new HCEdit (new RequestField (PARAM_TO, "")))
                                                   .setHelpText (EVesStatusText.HELP_VALID_TO.getDisplayText (aDisplayLocale)));
      aForm.addFormGroup (_confirmGroup (aDisplayLocale,
                                         EVesStatusText.CONFIRM_VALIDITY.getDisplayTextWithArgs (aDisplayLocale,
                                                                                                 sVESID)));
      aForm.addChild (new BootstrapSubmitButton ().addChild (EVesStatusText.BUTTON_VALIDITY.getDisplayText (aDisplayLocale))
                                                  .setName (PARAM_DO)
                                                  .setValue (DO_VALIDITY));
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
    final Locale aDisplayLocale = aWPEC.getDisplayLocale ();
    final BootstrapForm aForm = createFormSelfWithNonce (aWPEC);
    aForm.setEncTypeFileUpload ();
    _addHidden (aForm, aEntry, sGroup, sArtifact, sVersion);
    aForm.addChild (divWithCode (aDisplayLocale,
                                 EVesStatusText.ADD_STATUS_INTRO,
                                 "ves add-status",
                                 Long.toString (aService.getMaxSize ())));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabelMandatory (EVesStatusText.LABEL_STATUS_FILE.getDisplayText (aDisplayLocale))
                                                 .setCtrl (new BootstrapFileUpload (PARAM_FILE, aDisplayLocale)
                                                                                                               .setCustomPlaceholder (EVesStatusText.NO_FILE_SELECTED.getDisplayText (aDisplayLocale))));
    aForm.addFormGroup (new BootstrapFormGroup ().setLabel (EVesStatusText.LABEL_EXPECTED_SHA256.getDisplayText (aDisplayLocale))
                                                 .setCtrl (new HCEdit (new RequestField (PARAM_SHA256, "")))
                                                 .setHelpText (EVesStatusText.HELP_EXPECTED_SHA256.getDisplayText (aDisplayLocale)));
    aForm.addFormGroup (_confirmGroup (aDisplayLocale,
                                       EVesStatusText.CONFIRM_ADD_STATUS.getDisplayTextWithArgs (aDisplayLocale,
                                                                                                 aEntry.getID ())));
    aForm.addChild (new BootstrapSubmitButton ().addChild (EVesStatusText.BUTTON_ADD_STATUS.getDisplayText (aDisplayLocale))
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
    final Locale aDisplayLocale = aWPEC.getDisplayLocale ();
    if (!aWPEC.params ().isCheckBoxCheckedNoHiddenField (PARAM_CONFIRM))
    {
      aNodeList.addChild (error (EVesStatusText.ERR_NOT_CONFIRMED.getDisplayText (aDisplayLocale)));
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
                                                     aDisplayLocale,
                                                     EVesStatusText.DT_VALID_FROM,
                                                     aWPEC.params ().getAsStringTrimmed (PARAM_FROM),
                                                     aValid);
        final OffsetDateTime aTo = _parseDateTime (aNodeList,
                                                   aDisplayLocale,
                                                   EVesStatusText.DT_VALID_TO,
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
          aNodeList.addChild (error (EVesStatusText.ERR_NO_FILE.getDisplayTextWithArgs (aDisplayLocale,
                                                                                        String.valueOf (aService.getMaxSize ()))));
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
        aNodeList.addChild (error (EVesStatusText.ERR_UNKNOWN_OPERATION.getDisplayText (aDisplayLocale)));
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
    final Locale aDisplayLocale = aWPEC.getDisplayLocale ();
    final RepositoryLoadResult aLoadResult = RepositoryRegistry.getInstance ().getLoadResult ();
    final ICommonsList <RepositoryEntry> aOpen = aLoadResult.getAllEntries ().getAll (RepositoryEntry::isOpen);
    if (aOpen.isEmpty ())
    {
      aNodeList.addChild (warnWithRepositoriesLink (aWPEC,
                                                    EVesStatusText.WARN_NO_REPOSITORY_BEFORE,
                                                    EVesStatusText.WARN_NO_REPOSITORY_AFTER));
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
    if (StringHelper.isNotEmpty (sDo) && isPostWithValidNonce (aWPEC))
    {
      if (!bMayWrite)
        aNodeList.addChild (error (EVesStatusText.ERR_ROLE_UPLOADER.getDisplayText (aDisplayLocale)));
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
        _showStatus (aDisplayLocale, aNodeList, aInfo);
        if (aInfo.isVESExisting ())
        {
          if (!bMayWrite)
            aNodeList.addChild (info (EVesStatusText.ERR_ROLE_UPLOADER.getDisplayText (aDisplayLocale)));
          else
            if (!bRepoWritable)
              aNodeList.addChild (info (EVesStatusText.INFO_REPO_READ_ONLY.getDisplayTextWithArgs (aDisplayLocale,
                                                                                                   aEntry.getID ())));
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
