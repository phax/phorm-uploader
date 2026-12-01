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
import com.helger.base.string.StringHelper;
import com.helger.collection.commons.ICommonsList;
import com.helger.diver.api.coord.DVRCoordinate;
import com.helger.html.hc.html.forms.HCEdit;
import com.helger.html.hc.html.forms.HCHiddenField;
import com.helger.html.hc.html.grouping.HCDiv;
import com.helger.html.hc.html.tabular.HCCol;
import com.helger.html.hc.html.tabular.HCRow;
import com.helger.html.hc.html.textlevel.HCA;
import com.helger.html.hc.html.textlevel.HCCode;
import com.helger.html.hc.impl.HCNodeList;
import com.helger.phorm.uploader.repo.IRepositoryAction;
import com.helger.phorm.uploader.repo.RepositoryAccessException;
import com.helger.phorm.uploader.repo.RepositoryArtefactInfo;
import com.helger.phorm.uploader.repo.RepositoryBrowseException;
import com.helger.phorm.uploader.repo.RepositoryBrowser;
import com.helger.phorm.uploader.repo.RepositoryEntry;
import com.helger.phorm.uploader.repo.RepositoryLoadResult;
import com.helger.phorm.uploader.repo.RepositoryRegistry;
import com.helger.phorm.uploader.repo.RepositoryVersionInfo;
import com.helger.phorm.uploader.text.EBrowseText;
import com.helger.phorm.uploader.text.ECommonText;
import com.helger.phorm.uploader.ui.AbstractAppWebPage;
import com.helger.photon.bootstrap5.button.BootstrapSubmitButton;
import com.helger.photon.bootstrap5.form.BootstrapForm;
import com.helger.photon.bootstrap5.form.BootstrapFormGroup;
import com.helger.photon.bootstrap5.table.BootstrapTable;
import com.helger.photon.core.form.RequestField;
import com.helger.photon.uicore.html.select.HCExtSelect;
import com.helger.photon.uicore.page.WebPageExecutionContext;
import com.helger.url.SimpleURL;

/**
 * Browse a repository (read-only): groups and artifacts if the repository has a top-level table of
 * contents, the versions of an artefact and the lookup of a single artefact (existence and hash).
 * Everything on this page only reads.
 *
 * @author Philip Helger
 */
public final class PageSecureBrowse extends AbstractAppWebPage
{
  private static final String PARAM_REPO = "repo";
  private static final String PARAM_GROUP = "group";
  private static final String PARAM_ARTIFACT = "artifact";
  private static final String PARAM_COORDINATE = "coordinate";
  private static final String PARAM_EXT = "ext";
  private static final String DEFAULT_EXT = RepositoryBrowser.FILE_EXT_VES;

  public PageSecureBrowse (@NonNull @Nonempty final String sID)
  {
    super (sID, EBrowseText.PAGE_NAME);
  }

  @NonNull
  private static String _yesNo (@NonNull final Locale aDisplayLocale, final boolean b)
  {
    return (b ? ECommonText.YES : ECommonText.NO).getDisplayText (aDisplayLocale);
  }

  @NonNull
  private static SimpleURL _url (@NonNull final WebPageExecutionContext aWPEC, @NonNull final RepositoryEntry aEntry)
  {
    return aWPEC.getSelfHref ().add (PARAM_REPO, aEntry.getID ());
  }

  /**
   * Run a read on the storage of a repository while holding the registry lock, so that a reload of
   * the repository configuration cannot close the storage in the meantime.
   */
  private static <T> T _read (@NonNull final RepositoryEntry aEntry, @NonNull final IRepositoryAction <T> aAction)
  {
    try
    {
      return RepositoryRegistry.getInstance ().withReadAccess (aEntry.getID (), aAction);
    }
    catch (final RepositoryAccessException ex)
    {
      throw new RepositoryBrowseException (ex.getMessageObject ());
    }
  }

  private void _showGroups (@NonNull final WebPageExecutionContext aWPEC,
                            @NonNull final HCNodeList aNodeList,
                            @NonNull final RepositoryEntry aEntry,
                            final String sGroup)
  {
    final Locale aDisplayLocale = aWPEC.getDisplayLocale ();
    final HCDiv aDiv = new HCDiv ();
    final ICommonsList <String> aGroups;
    final ICommonsList <String> aArtifacts;
    if (StringHelper.isEmpty (sGroup))
    {
      aDiv.addChild (new HCDiv ().addChild (EBrowseText.TOP_LEVEL_GROUPS.getDisplayText (aDisplayLocale)));
      aGroups = _read (aEntry, RepositoryBrowser::getTopLevelGroups);
      aArtifacts = null;
    }
    else
    {
      aDiv.addChild (divWithCode (aDisplayLocale, EBrowseText.GROUP_HEADING, sGroup));
      aGroups = _read (aEntry, e -> RepositoryBrowser.getSubGroups (e, sGroup));
      aArtifacts = _read (aEntry, e -> RepositoryBrowser.getArtifacts (e, sGroup));
    }
    if (aGroups.isEmpty () && (aArtifacts == null || aArtifacts.isEmpty ()))
      aDiv.addChild (new HCDiv ().addChild (EBrowseText.NOTHING_FOUND.getDisplayText (aDisplayLocale)));
    for (final String sSubGroup : aGroups)
      aDiv.addChild (new HCDiv ().addChild (EBrowseText.GROUP.getDisplayText (aDisplayLocale))
                                 .addChild (new HCA (_url (aWPEC, aEntry).add (PARAM_GROUP, sSubGroup)).addChild (
                                                                                                                  sSubGroup)));
    if (aArtifacts != null)
      for (final String sArtifact : aArtifacts)
        aDiv.addChild (new HCDiv ().addChild (EBrowseText.ARTIFACT.getDisplayText (aDisplayLocale))
                                   .addChild (new HCA (_url (aWPEC, aEntry).add (PARAM_GROUP, sGroup)
                                                                           .add (PARAM_ARTIFACT, sArtifact)).addChild (
                                                                                                                       sArtifact)));
    if (StringHelper.isNotEmpty (sGroup))
      aDiv.addChild (new HCDiv ().addChild (new HCA (_url (aWPEC, aEntry)).addChild (EBrowseText.BACK_TO_TOP
                                                                                                            .getDisplayText (aDisplayLocale))));
    aNodeList.addChild (aDiv);
  }

  private void _showVersions (@NonNull final WebPageExecutionContext aWPEC,
                              @NonNull final HCNodeList aNodeList,
                              @NonNull final RepositoryEntry aEntry,
                              @NonNull final String sGroup,
                              @NonNull final String sArtifact)
  {
    final Locale aDisplayLocale = aWPEC.getDisplayLocale ();
    aNodeList.addChild (divWithCodes (aDisplayLocale,
                                      EBrowseText.VERSIONS_OF,
                                      sGroup + ":" + sArtifact,
                                      aEntry.getID ()));
    final ICommonsList <RepositoryVersionInfo> aVersions = _read (aEntry,
                                                                  e -> RepositoryBrowser.getVersions (e,
                                                                                                      sGroup,
                                                                                                      sArtifact));
    if (aVersions.isEmpty ())
    {
      aNodeList.addChild (warn (EBrowseText.WARN_NO_VERSION.getDisplayTextWithArgs (aDisplayLocale,
                                                                                    sGroup + ":" + sArtifact)));
      return;
    }
    final BootstrapTable aTable = new BootstrapTable (HCCol.star (),
                                                      HCCol.star (),
                                                      HCCol.star (),
                                                      HCCol.star (),
                                                      HCCol.star ());
    aTable.addHeaderRow ()
          .addCells (EBrowseText.TH_COORDINATE.getDisplayText (aDisplayLocale),
                     EBrowseText.TH_PUBLISHED.getDisplayText (aDisplayLocale),
                     EBrowseText.TH_KIND.getDisplayText (aDisplayLocale),
                     EBrowseText.TH_LATEST.getDisplayText (aDisplayLocale),
                     "");
    for (final RepositoryVersionInfo aVersion : aVersions)
    {
      final HCRow aRow = aTable.addBodyRow ();
      aRow.addCell (new HCCode ().addChild (aVersion.getCoordinate ()));
      aRow.addCell (aVersion.getPublishedDT () == null ? "" : aVersion.getPublishedDT ()
                                                                      .format (DateTimeFormatter.ISO_OFFSET_DATE_TIME));
      aRow.addCell ((aVersion.isSnapshot () ? EBrowseText.KIND_SNAPSHOT : EBrowseText.KIND_RELEASE).getDisplayText (
                                                                                                                    aDisplayLocale));
      String sLatest = "";
      if (aVersion.isLatest ())
        sLatest = EBrowseText.LATEST.getDisplayText (aDisplayLocale);
      if (aVersion.isLatestRelease ())
        sLatest += (sLatest.isEmpty () ? "" : ", ") + EBrowseText.LATEST_RELEASE.getDisplayText (aDisplayLocale);
      aRow.addCell (sLatest);
      aRow.addCell (new HCA (aWPEC.getSelfHref ()
                                  .add (PARAM_REPO, aEntry.getID ())
                                  .add (PARAM_GROUP, sGroup)
                                  .add (PARAM_ARTIFACT, sArtifact)
                                  .add (PARAM_COORDINATE, aVersion.getCoordinate ())).addChild (EBrowseText.LINK_LOOK_UP
                                                                                                                        .getDisplayText (aDisplayLocale)));
    }
    aNodeList.addChild (aTable);
  }

  private void _showLookup (@NonNull final Locale aDisplayLocale,
                            @NonNull final HCNodeList aNodeList,
                            @NonNull final RepositoryEntry aEntry,
                            @NonNull final String sCoordinate,
                            @NonNull final String sFileExtInput)
  {
    // Same rules as "scuba exists"
    final DVRCoordinate aCoord = RepositoryBrowser.parseStaticCoordinate (sCoordinate);
    if (aCoord == null)
    {
      aNodeList.addChild (error (EBrowseText.ERR_INVALID_COORDINATE.getDisplayTextWithArgs (aDisplayLocale,
                                                                                            sCoordinate)));
      return;
    }
    final String sFileExt = RepositoryBrowser.normalizeFileExt (sFileExtInput);
    if (sFileExt == null)
    {
      aNodeList.addChild (error (EBrowseText.ERR_NO_EXTENSION.getDisplayText (aDisplayLocale)));
      return;
    }

    final RepositoryArtefactInfo aInfo = _read (aEntry, e -> RepositoryBrowser.lookup (e, aCoord, sFileExt));
    final BootstrapTable aTable = new BootstrapTable (HCCol.star (), HCCol.star ());
    aTable.addBodyRow ().addCells (EBrowseText.ROW_REPOSITORY.getDisplayText (aDisplayLocale), aEntry.getID ());
    aTable.addBodyRow ().addCells (EBrowseText.TH_COORDINATE.getDisplayText (aDisplayLocale), aInfo.getCoordinate ());
    aTable.addBodyRow ().addCells (EBrowseText.ROW_FILE_EXT.getDisplayText (aDisplayLocale), aInfo.getFileExt ());
    aTable.addBodyRow ()
          .addCells (EBrowseText.ROW_EXISTS.getDisplayText (aDisplayLocale),
                     _yesNo (aDisplayLocale, aInfo.isExisting ()));
    if (aInfo.isExisting ())
    {
      aTable.addBodyRow ()
            .addCells (EBrowseText.ROW_SHA256.getDisplayText (aDisplayLocale),
                       aInfo.getSha256Hex () == null ? EBrowseText.NOT_AVAILABLE.getDisplayText (aDisplayLocale) : aInfo
                                                                                                                        .getSha256Hex ());
      if (aInfo.getStatusExists () != null)
        aTable.addBodyRow ()
              .addCells (EBrowseText.ROW_STATUS_FILE.getDisplayText (aDisplayLocale),
                         _yesNo (aDisplayLocale, aInfo.getStatusExists ().booleanValue ()));
      aTable.addBodyRow ()
            .addCells (EBrowseText.TH_KIND.getDisplayText (aDisplayLocale),
                       (aCoord.getVersionObj ().isStaticSnapshotVersion () ? EBrowseText.KIND_SNAPSHOT
                                                                           : EBrowseText.KIND_RELEASE_WORM).getDisplayText (aDisplayLocale));
    }
    aNodeList.addChild (aTable);
  }

  @Override
  protected void fillContent (@NonNull final WebPageExecutionContext aWPEC)
  {
    final HCNodeList aNodeList = aWPEC.getNodeList ();
    final Locale aDisplayLocale = aWPEC.getDisplayLocale ();
    final RepositoryLoadResult aResult = RepositoryRegistry.getInstance ().getLoadResult ();
    final ICommonsList <RepositoryEntry> aOpen = aResult.getAllEntries ().getAll (RepositoryEntry::isOpen);
    if (aOpen.isEmpty ())
    {
      aNodeList.addChild (warnWithRepositoriesLink (aWPEC,
                                                    EBrowseText.WARN_NO_REPOSITORY_BEFORE,
                                                    EBrowseText.WARN_NO_REPOSITORY_AFTER));
      return;
    }

    final String sRepoID = aWPEC.params ().getAsStringTrimmed (PARAM_REPO);
    RepositoryEntry aEntry = aResult.getEntryOfID (sRepoID);
    if (aEntry == null || !aEntry.isOpen ())
      aEntry = aOpen.getFirstOrNull ();
    final String sGroup = aWPEC.params ().getAsStringTrimmed (PARAM_GROUP);
    final String sArtifact = aWPEC.params ().getAsStringTrimmed (PARAM_ARTIFACT);
    final String sCoordinate = aWPEC.params ().getAsStringTrimmed (PARAM_COORDINATE);
    final String sExt = aWPEC.params ().getAsStringTrimmed (PARAM_EXT);

    final HCExtSelect aRepoSelect = new HCExtSelect (new RequestField (PARAM_REPO, aEntry.getID ()));
    for (final RepositoryEntry aOne : aOpen)
      aRepoSelect.addOption (aOne.getID (), aOne.getID () + " (" + aOne.getType () + ")");

    // Form 1: versions of an artefact
    {
      final BootstrapForm aForm = aNodeList.addAndReturnChild (new BootstrapForm (aWPEC));
      aForm.addChild (divWithCode (aDisplayLocale, EBrowseText.VERSIONS_INTRO, "scuba versions"));
      aForm.addFormGroup (new BootstrapFormGroup ().setLabel (EBrowseText.LABEL_REPOSITORY.getDisplayText (aDisplayLocale))
                                                   .setCtrl (aRepoSelect));
      aForm.addFormGroup (new BootstrapFormGroup ().setLabel (EBrowseText.LABEL_GROUP_ID.getDisplayText (aDisplayLocale))
                                                   .setCtrl (new HCEdit (new RequestField (PARAM_GROUP, sGroup))));
      aForm.addFormGroup (new BootstrapFormGroup ().setLabel (EBrowseText.LABEL_ARTIFACT_ID.getDisplayText (aDisplayLocale))
                                                   .setCtrl (new HCEdit (new RequestField (PARAM_ARTIFACT,
                                                                                           sArtifact))));
      aForm.addChild (new BootstrapSubmitButton ().addChild (EBrowseText.BUTTON_SHOW_VERSIONS.getDisplayText (aDisplayLocale)));
    }

    try
    {
      // Drill down only if the repository can list its groups
      if (_read (aEntry, RepositoryBrowser::canEnumerate).booleanValue ())
      {
        aNodeList.addChild (divWithCode (aDisplayLocale, EBrowseText.GROUPS_AS_OF, aEntry.getID ()));
        _showGroups (aWPEC, aNodeList, aEntry, StringHelper.isEmpty (sArtifact) ? sGroup : null);
      }
      else
        aNodeList.addChild (info (EBrowseText.INFO_NO_TOC.getDisplayTextWithArgs (aDisplayLocale, aEntry.getID ())));

      if (StringHelper.isNotEmpty (sGroup) && StringHelper.isNotEmpty (sArtifact))
        _showVersions (aWPEC, aNodeList, aEntry, sGroup, sArtifact);
    }
    catch (final RepositoryBrowseException ex)
    {
      aNodeList.addChild (error (ex.getMessage (aDisplayLocale)));
    }

    // Form 2: look up a single artefact
    {
      final BootstrapForm aForm = aNodeList.addAndReturnChild (new BootstrapForm (aWPEC));
      aForm.addChild (divWithCode (aDisplayLocale, EBrowseText.LOOKUP_INTRO, "scuba exists"));
      aForm.addChild (new HCHiddenField (PARAM_REPO, aEntry.getID ()));
      aForm.addFormGroup (new BootstrapFormGroup ().setLabel (EBrowseText.LABEL_COORDINATE.getDisplayText (aDisplayLocale))
                                                   .setCtrl (new HCEdit (new RequestField (PARAM_COORDINATE,
                                                                                           sCoordinate)))
                                                   .setHelpText (EBrowseText.HELP_COORDINATE.getDisplayText (aDisplayLocale)));
      aForm.addFormGroup (new BootstrapFormGroup ().setLabel (EBrowseText.LABEL_FILE_EXT.getDisplayText (aDisplayLocale))
                                                   .setCtrl (new HCEdit (new RequestField (PARAM_EXT,
                                                                                           StringHelper.isEmpty (sExt) ? DEFAULT_EXT
                                                                                                                       : sExt))));
      aForm.addChild (new BootstrapSubmitButton ().addChild (EBrowseText.BUTTON_LOOK_UP.getDisplayText (aDisplayLocale)));
    }

    if (StringHelper.isNotEmpty (sCoordinate))
    {
      try
      {
        _showLookup (aDisplayLocale, aNodeList, aEntry, sCoordinate, StringHelper.isEmpty (sExt) ? DEFAULT_EXT : sExt);
      }
      catch (final RepositoryBrowseException ex)
      {
        aNodeList.addChild (error (ex.getMessage (aDisplayLocale)));
      }
    }
  }
}
