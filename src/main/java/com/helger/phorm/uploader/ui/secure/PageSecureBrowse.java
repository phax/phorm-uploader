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
    super (sID, "Browse");
  }

  @NonNull
  private static String _yesNo (final boolean b)
  {
    return b ? "Yes" : "No";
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
      throw new RepositoryBrowseException (ex.getMessage ());
    }
  }

  private void _showGroups (@NonNull final WebPageExecutionContext aWPEC,
                            @NonNull final HCNodeList aNodeList,
                            @NonNull final RepositoryEntry aEntry,
                            final String sGroup)
  {
    final HCDiv aDiv = new HCDiv ();
    final ICommonsList <String> aGroups;
    final ICommonsList <String> aArtifacts;
    if (StringHelper.isEmpty (sGroup))
    {
      aDiv.addChild (new HCDiv ().addChild ("Top level groups:"));
      aGroups = _read (aEntry, RepositoryBrowser::getTopLevelGroups);
      aArtifacts = null;
    }
    else
    {
      aDiv.addChild (new HCDiv ().addChild ("Group ").addChild (new HCCode ().addChild (sGroup)).addChild (":"));
      aGroups = _read (aEntry, e -> RepositoryBrowser.getSubGroups (e, sGroup));
      aArtifacts = _read (aEntry, e -> RepositoryBrowser.getArtifacts (e, sGroup));
    }
    if (aGroups.isEmpty () && (aArtifacts == null || aArtifacts.isEmpty ()))
      aDiv.addChild (new HCDiv ().addChild ("Nothing found."));
    for (final String sSubGroup : aGroups)
      aDiv.addChild (new HCDiv ().addChild ("Group: ")
                                 .addChild (new HCA (_url (aWPEC, aEntry).add (PARAM_GROUP, sSubGroup)).addChild (sSubGroup)));
    if (aArtifacts != null)
      for (final String sArtifact : aArtifacts)
        aDiv.addChild (new HCDiv ().addChild ("Artifact: ")
                                   .addChild (new HCA (_url (aWPEC, aEntry).add (PARAM_GROUP, sGroup)
                                                                  .add (PARAM_ARTIFACT, sArtifact)).addChild (sArtifact)));
    if (StringHelper.isNotEmpty (sGroup))
      aDiv.addChild (new HCDiv ().addChild (new HCA (_url (aWPEC, aEntry)).addChild ("Back to the top level")));
    aNodeList.addChild (aDiv);
  }

  private void _showVersions (@NonNull final WebPageExecutionContext aWPEC,
                              @NonNull final HCNodeList aNodeList,
                              @NonNull final RepositoryEntry aEntry,
                              @NonNull final String sGroup,
                              @NonNull final String sArtifact)
  {
    aNodeList.addChild (new HCDiv ().addChild ("Versions of ")
                                    .addChild (new HCCode ().addChild (sGroup + ":" + sArtifact))
                                    .addChild (" in repository ")
                                    .addChild (new HCCode ().addChild (aEntry.getID ()))
                                    .addChild (":"));
    final ICommonsList <RepositoryVersionInfo> aVersions = _read (aEntry, e -> RepositoryBrowser.getVersions (e, sGroup, sArtifact));
    if (aVersions.isEmpty ())
    {
      aNodeList.addChild (warn ("The repository contains no version of '" + sGroup + ":" + sArtifact + "'."));
      return;
    }
    final BootstrapTable aTable = new BootstrapTable (HCCol.star (),
                                                      HCCol.star (),
                                                      HCCol.star (),
                                                      HCCol.star (),
                                                      HCCol.star ());
    aTable.addHeaderRow ().addCells ("Coordinate", "Published", "Kind", "Latest", "");
    for (final RepositoryVersionInfo aVersion : aVersions)
    {
      final HCRow aRow = aTable.addBodyRow ();
      aRow.addCell (new HCCode ().addChild (aVersion.getCoordinate ()));
      aRow.addCell (aVersion.getPublishedDT () == null ? ""
                                                       : aVersion.getPublishedDT ()
                                                                 .format (DateTimeFormatter.ISO_OFFSET_DATE_TIME));
      aRow.addCell (aVersion.isSnapshot () ? "SNAPSHOT (may be overwritten)" : "Release");
      String sLatest = "";
      if (aVersion.isLatest ())
        sLatest = "latest";
      if (aVersion.isLatestRelease ())
        sLatest += (sLatest.isEmpty () ? "" : ", ") + "latest release";
      aRow.addCell (sLatest);
      aRow.addCell (new HCA (aWPEC.getSelfHref ()
                                  .add (PARAM_REPO, aEntry.getID ())
                                  .add (PARAM_GROUP, sGroup)
                                  .add (PARAM_ARTIFACT, sArtifact)
                                  .add (PARAM_COORDINATE, aVersion.getCoordinate ())).addChild ("Look up"));
    }
    aNodeList.addChild (aTable);
  }

  private void _showLookup (@NonNull final HCNodeList aNodeList,
                            @NonNull final RepositoryEntry aEntry,
                            @NonNull final String sCoordinate,
                            @NonNull final String sFileExtInput)
  {
    // Same rules as "scuba exists"
    final DVRCoordinate aCoord = RepositoryBrowser.parseStaticCoordinate (sCoordinate);
    if (aCoord == null)
    {
      aNodeList.addChild (error ("'" +
                                 sCoordinate +
                                 "' is not a valid coordinate - expected 'groupID:artifactID:version[:classifier]' with a static version."));
      return;
    }
    final String sFileExt = RepositoryBrowser.normalizeFileExt (sFileExtInput);
    if (sFileExt == null)
    {
      aNodeList.addChild (error ("Please provide a file extension, e.g. '.ves' or '.xsd'."));
      return;
    }

    final RepositoryArtefactInfo aInfo = _read (aEntry, e -> RepositoryBrowser.lookup (e, aCoord, sFileExt));
    final BootstrapTable aTable = new BootstrapTable (HCCol.star (), HCCol.star ());
    aTable.addBodyRow ().addCells ("Repository", aEntry.getID ());
    aTable.addBodyRow ().addCells ("Coordinate", aInfo.getCoordinate ());
    aTable.addBodyRow ().addCells ("File extension", aInfo.getFileExt ());
    aTable.addBodyRow ().addCells ("Exists", _yesNo (aInfo.isExisting ()));
    if (aInfo.isExisting ())
    {
      aTable.addBodyRow ()
            .addCells ("SHA-256 (stored)", aInfo.getSha256Hex () == null ? "not available" : aInfo.getSha256Hex ());
      if (aInfo.getStatusExists () != null)
        aTable.addBodyRow ().addCells ("VES status file", _yesNo (aInfo.getStatusExists ().booleanValue ()));
      aTable.addBodyRow ()
            .addCells ("Kind", aCoord.getVersionObj ().isStaticSnapshotVersion () ? "SNAPSHOT (may be overwritten)"
                                                                                  : "Release (write once)");
    }
    aNodeList.addChild (aTable);
  }

  @Override
  protected void fillContent (@NonNull final WebPageExecutionContext aWPEC)
  {
    final HCNodeList aNodeList = aWPEC.getNodeList ();
    final RepositoryLoadResult aResult = RepositoryRegistry.getInstance ().getLoadResult ();
    final ICommonsList <RepositoryEntry> aOpen = aResult.getAllEntries ().getAll (RepositoryEntry::isOpen);
    if (aOpen.isEmpty ())
    {
      aNodeList.addChild (warn ("No repository is available. See the page 'Repositories'."));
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
      aForm.addChild (new HCDiv ().addChild ("Show the versions of an artefact (like ").addChild (new HCCode ().addChild ("scuba versions")).addChild (")"));
      aForm.addFormGroup (new BootstrapFormGroup ().setLabel ("Repository").setCtrl (aRepoSelect));
      aForm.addFormGroup (new BootstrapFormGroup ().setLabel ("Group ID")
                                                   .setCtrl (new HCEdit (new RequestField (PARAM_GROUP, sGroup))));
      aForm.addFormGroup (new BootstrapFormGroup ().setLabel ("Artifact ID")
                                                   .setCtrl (new HCEdit (new RequestField (PARAM_ARTIFACT, sArtifact))));
      aForm.addChild (new BootstrapSubmitButton ().addChild ("Show versions"));
    }

    try
    {
      // Drill down only if the repository can list its groups
      if (_read (aEntry, RepositoryBrowser::canEnumerate).booleanValue ())
      {
        aNodeList.addChild (new HCDiv ().addChild (new HCCode ().addChild (aEntry.getID ()))
                                        .addChild (" - groups and artifacts as of the time the repository was read"));
        _showGroups (aWPEC, aNodeList, aEntry, StringHelper.isEmpty (sArtifact) ? sGroup : null);
      }
      else
        aNodeList.addChild (info ("The repository '" +
                                  aEntry.getID () +
                                  "' has no top-level table of contents, so groups and artifacts cannot be listed. Enter the group ID and artifact ID instead."));

      if (StringHelper.isNotEmpty (sGroup) && StringHelper.isNotEmpty (sArtifact))
        _showVersions (aWPEC, aNodeList, aEntry, sGroup, sArtifact);
    }
    catch (final RepositoryBrowseException ex)
    {
      aNodeList.addChild (error (ex.getMessage ()));
    }

    // Form 2: look up a single artefact
    {
      final BootstrapForm aForm = aNodeList.addAndReturnChild (new BootstrapForm (aWPEC));
      aForm.addChild (new HCDiv ().addChild ("Look up an artefact: existence and stored hash (like ")
                                  .addChild (new HCCode ().addChild ("scuba exists"))
                                  .addChild (")"));
      aForm.addChild (new HCHiddenField (PARAM_REPO, aEntry.getID ()));
      aForm.addFormGroup (new BootstrapFormGroup ().setLabel ("Coordinate")
                                                   .setCtrl (new HCEdit (new RequestField (PARAM_COORDINATE,
                                                                                            sCoordinate))).setHelpText ("groupID:artifactID:version[:classifier]"));
      aForm.addFormGroup (new BootstrapFormGroup ().setLabel ("File extension")
                                                   .setCtrl (new HCEdit (new RequestField (PARAM_EXT,
                                                                                            StringHelper.isEmpty (sExt) ? DEFAULT_EXT
                                                                                                                        : sExt))));
      aForm.addChild (new BootstrapSubmitButton ().addChild ("Look up"));
    }

    if (StringHelper.isNotEmpty (sCoordinate))
    {
      try
      {
        _showLookup (aNodeList, aEntry, sCoordinate, StringHelper.isEmpty (sExt) ? DEFAULT_EXT : sExt);
      }
      catch (final RepositoryBrowseException ex)
      {
        aNodeList.addChild (error (ex.getMessage ()));
      }
    }
  }
}
