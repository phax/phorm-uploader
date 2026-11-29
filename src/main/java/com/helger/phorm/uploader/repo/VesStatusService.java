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
package com.helger.phorm.uploader.repo;

import java.io.IOException;
import java.io.InputStream;
import java.time.OffsetDateTime;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.functional.IThrowingSupplier;
import com.helger.base.state.EChange;
import com.helger.base.string.StringHelper;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.datetime.helper.PDTFactory;
import com.helger.datetime.xml.XMLOffsetDateTime;
import com.helger.diagnostics.error.list.ErrorList;
import com.helger.diver.api.coord.DVRCoordinate;
import com.helger.diver.api.version.DVRVersion;
import com.helger.diver.repo.ERepoHashState;
import com.helger.diver.repo.IRepoStorageReadItem;
import com.helger.diver.repo.RepoStorageKeyOfArtefact;
import com.helger.diver.repo.toc.IRepoStorageWithToc;
import com.helger.phive.ves.engine.load.VESLoader;
import com.helger.phive.ves.engine.load.VESLoaderPseudoVersionResolver;
import com.helger.phive.ves.model.v1.VESStatus1Marshaller;
import com.helger.phive.ves.v10.VesStatusHistoryItemType;
import com.helger.phive.ves.v10.VesStatusReplacementType;
import com.helger.phive.ves.v10.VesStatusType;
import com.helger.phorm.uploader.config.AppSettings;
import com.helger.photon.audit.AuditHelper;
import com.helger.scuba.api.repo.RepoKeyAlreadyInUseException;
import com.helger.scuba.api.repo.ScubaException;
import com.helger.scuba.phive.upload.PhiveUploader;
import com.helger.scuba.upload.ScubaUploader;
import com.helger.scuba.validator.UploadContentValidator;

/**
 * Reads and changes the status (the <code>.status</code> file) of the VES of a repository, on top
 * of the ph-scuba library: <code>ves add-status</code>, <code>ves deprecate</code>,
 * <code>ves undeprecate</code>, <code>ves validity</code> and <code>ves latest</code>,
 * <code>ves latest-release</code>, <code>ves latest-active</code>. Only VES of the selected
 * repository are handled, never built-in ones.<br>
 * The status files are exempt from the WORM policy (see {@link WormPolicy}): the operations replace
 * the status file and append an item to its history. The VES file itself is never touched. All
 * changes run under the write lock of the repository, see
 * {@link RepositoryRegistry#withWriteAccess(String, long, IRepositoryAction)}, and every attempt to
 * change a status (also a refused one) is audited. Reading does not need a lock but keeps the
 * storage open.<br>
 * The order of the checks of a change follows the CLI: VESID, author, repository writable, the VES
 * exists, operation specific checks. Differences to the CLI: <code>add-status</code> additionally
 * requires that the VES exists (otherwise the version would be added to the table of contents of a
 * VES that is not there) and refuses an existing status file (the CLI needs
 * <code>--overwrite</code> for that, which this application does not offer - use the other
 * operations to change a status).
 *
 * @author Philip Helger
 */
public final class VesStatusService
{
  /** The audit action of an attempt to change a VES status */
  public static final String AUDIT_ACTION = "ves-status";

  private static final Logger LOGGER = LoggerFactory.getLogger (VesStatusService.class);

  /**
   * A change of a status that runs under the write lock.
   */
  @FunctionalInterface
  private interface IStatusChange
  {
    /**
     * @param aEntry
     *        The repository. May not be <code>null</code>.
     * @param aVESID
     *        The VESID. May not be <code>null</code>.
     * @param aUploader
     *        The uploader to use. May not be <code>null</code>.
     * @return The outcome, <code>null</code> if a precondition is not met. In that case the refusal
     *         message was added to the details.
     */
    @Nullable
    EChange change (@NonNull RepositoryEntry aEntry,
                    @NonNull DVRCoordinate aVESID,
                    @NonNull PhiveUploader aUploader,
                    @NonNull ICommonsList <String> aDetails);
  }

  private final RepositoryRegistry m_aRegistry;
  private final long m_nMaxSize;
  private final long m_nLockTimeoutMillis;

  /**
   * Constructor
   *
   * @param aRegistry
   *        The repository registry. May not be <code>null</code>.
   * @param nMaxSize
   *        The maximum size of an uploaded status file in bytes.
   * @param nLockTimeoutMillis
   *        The maximum duration in milliseconds to wait for the write lock of a repository.
   */
  public VesStatusService (@NonNull final RepositoryRegistry aRegistry,
                           final long nMaxSize,
                           final long nLockTimeoutMillis)
  {
    ValueEnforcer.notNull (aRegistry, "Registry");
    m_aRegistry = aRegistry;
    m_nMaxSize = nMaxSize;
    m_nLockTimeoutMillis = nLockTimeoutMillis;
  }

  /**
   * @return A service on the global repository registry with the limits of the configuration.
   */
  @NonNull
  public static VesStatusService createDefault ()
  {
    return new VesStatusService (RepositoryRegistry.getInstance (),
                                 AppSettings.getUploadMaxSize (),
                                 AppSettings.getUploadLockTimeoutMillis ());
  }

  public long getMaxSize ()
  {
    return m_nMaxSize;
  }

  // ---------------------------------------------------------------------------------------------
  // Reading
  // ---------------------------------------------------------------------------------------------

  @Nullable
  private static OffsetDateTime _toODT (@Nullable final XMLOffsetDateTime aDT)
  {
    return aDT == null ? null : aDT.toOffsetDateTime ();
  }

  @NonNull
  private static String _getVESID (@NonNull final String sGroupID,
                                   @NonNull final String sArtifactID,
                                   @NonNull final String sVersion,
                                   @Nullable final String sClassifier)
  {
    final StringBuilder aSB = new StringBuilder ();
    aSB.append (sGroupID).append (':').append (sArtifactID).append (':').append (sVersion);
    if (StringHelper.isNotEmpty (sClassifier))
      aSB.append (':').append (sClassifier);
    return aSB.toString ();
  }

  @NonNull
  private static VesStatusInfo _readStatus (@NonNull final RepositoryEntry aEntry, @NonNull final DVRCoordinate aVESID)
  {
    final IRepoStorageWithToc aStorage = aEntry.getStorage ().getRepoStorage ();
    final String sVESID = aVESID.getAsSingleID ();
    final boolean bVESExists = aStorage.exists (RepoStorageKeyOfArtefact.of (aVESID, VESLoader.FILE_EXT_VES));
    final ICommonsList <VesStatusInfo.HistoryEntry> aHistory = new CommonsArrayList <> ();

    final IRepoStorageReadItem aItem = aStorage.read (RepoStorageKeyOfArtefact.of (aVESID, VESLoader.FILE_EXT_STATUS));
    if (aItem == null)
      return new VesStatusInfo (aEntry.getID (),
                                sVESID,
                                bVESExists,
                                false,
                                false,
                                null,
                                null,
                                null,
                                null,
                                null,
                                aHistory,
                                null);

    String sWarning = null;
    if (aItem.getHashState () == ERepoHashState.VERIFIED_NON_MATCHING)
      sWarning = "The hash value of the status file does not match its content - it may have been tampered with.";
    else
      if (aItem.getHashState () != ERepoHashState.VERIFIED_MATCHING)
        sWarning = "The hash value of the status file could not be verified (" +
                   aItem.getHashState ().getDisplayName () +
                   ").";

    VesStatusType aStatus = null;
    try (final InputStream aIS = aItem.getContent ().getBufferedInputStream ())
    {
      aStatus = new VESStatus1Marshaller ().read (aIS);
    }
    catch (final IOException | RuntimeException ex)
    {
      LOGGER.warn ("Failed to read the status of '" +
                   sVESID +
                   "' in repository '" +
                   aEntry.getID () +
                   "': " +
                   ex.getClass ().getName () +
                   " - " +
                   ex.getMessage ());
    }
    if (aStatus == null)
    {
      final String sUnreadable = "The status file exists but cannot be read as a VES status.";
      return new VesStatusInfo (aEntry.getID (),
                                sVESID,
                                bVESExists,
                                true,
                                false,
                                null,
                                null,
                                null,
                                null,
                                null,
                                aHistory,
                                sWarning == null ? sUnreadable : sWarning + " " + sUnreadable);
    }

    String sReplacement = null;
    final VesStatusReplacementType aReplacement = aStatus.getReplacement ();
    if (aReplacement != null)
      sReplacement = _getVESID (aReplacement.getGroupId (),
                                aReplacement.getArtifactId (),
                                aReplacement.getVersion (),
                                aReplacement.getClassifier ());

    if (aStatus.getHistory () != null)
      for (final VesStatusHistoryItemType aItemType : aStatus.getHistory ().getHistoryItem ())
        aHistory.add (new VesStatusInfo.HistoryEntry (_toODT (aItemType.getChangeDateTime ()),
                                                      aItemType.getAuthor (),
                                                      aItemType.getValue ()));

    return new VesStatusInfo (aEntry.getID (),
                              sVESID,
                              bVESExists,
                              true,
                              aStatus.isDeprecated () != null && aStatus.isDeprecated ().booleanValue (),
                              aStatus.getDeprecationReason (),
                              sReplacement,
                              _toODT (aStatus.getValidFrom ()),
                              _toODT (aStatus.getValidTo ()),
                              _toODT (aStatus.getStatusLastModified ()),
                              aHistory,
                              sWarning);
  }

  /**
   * Read the current status of a VES.
   *
   * @param sRepositoryID
   *        The repository ID. May be <code>null</code>.
   * @param sVESID
   *        The VESID in the form <code>groupID:artifactID:version</code>. May be <code>null</code>.
   * @return The current state. Never <code>null</code>.
   * @throws IllegalArgumentException
   *         with a message that can be shown to the user, if the VESID is not valid
   * @throws RepositoryAccessException
   *         If the repository does not exist or is not open
   */
  @NonNull
  public VesStatusInfo readStatus (@Nullable final String sRepositoryID,
                                   @Nullable final String sVESID) throws RepositoryAccessException
  {
    final DVRCoordinate aVESID = UploadHelper.parseStaticCoordinate (sVESID);
    return m_aRegistry.withReadAccess (sRepositoryID, aEntry -> _readStatus (aEntry, aVESID));
  }

  /**
   * Resolve the pseudo versions <code>latest</code>, <code>latest-release</code> and
   * <code>latest-active</code> of a VES, like the CLI commands <code>ves latest</code>,
   * <code>ves latest-release</code> and <code>ves latest-active</code>.
   *
   * @param sRepositoryID
   *        The repository ID. May be <code>null</code>.
   * @param sGroupID
   *        The group ID. May be <code>null</code>.
   * @param sArtifactID
   *        The artifact ID. May be <code>null</code>.
   * @param aCheckDateTime
   *        The point in time for which the status is checked for <code>latest-active</code>. May be
   *        <code>null</code> to use now.
   * @return The result. Never <code>null</code>.
   * @throws IllegalArgumentException
   *         with a message that can be shown to the user, if the group ID or the artifact ID is
   *         missing
   * @throws RepositoryAccessException
   *         If the repository does not exist or is not open
   */
  @NonNull
  public VesLatestInfo getLatest (@Nullable final String sRepositoryID,
                                  @Nullable final String sGroupID,
                                  @Nullable final String sArtifactID,
                                  @Nullable final OffsetDateTime aCheckDateTime) throws RepositoryAccessException
  {
    if (StringHelper.isEmpty (sGroupID) ||
        sGroupID.isBlank () ||
        StringHelper.isEmpty (sArtifactID) ||
        sArtifactID.isBlank ())
      throw new IllegalArgumentException ("The group ID and the artifact ID are required");
    final String sRealGroupID = sGroupID.trim ();
    final String sRealArtifactID = sArtifactID.trim ();
    final OffsetDateTime aRealCheckDateTime = aCheckDateTime != null ? aCheckDateTime
                                                                     : PDTFactory.getCurrentOffsetDateTime ();
    return m_aRegistry.withReadAccess (sRepositoryID, aEntry -> {
      final VESLoaderPseudoVersionResolver aResolver = new VESLoaderPseudoVersionResolver (aEntry.getStorage ()
                                                                                                 .getRepoStorage ());
      final DVRCoordinate aLatest = aResolver.getLatestVersion (sRealGroupID, sRealArtifactID, null);
      final DVRCoordinate aLatestRelease = aResolver.getLatestReleaseVersion (sRealGroupID, sRealArtifactID, null);
      final DVRCoordinate aLatestActive = aResolver.getLatestActiveVersion (sRealGroupID,
                                                                            sRealArtifactID,
                                                                            null,
                                                                            aRealCheckDateTime);
      return new VesLatestInfo (sRealGroupID,
                                sRealArtifactID,
                                aLatest == null ? null : aLatest.getAsSingleID (),
                                aLatestRelease == null ? null : aLatestRelease.getAsSingleID (),
                                aLatestActive == null ? null : aLatestActive.getAsSingleID (),
                                aRealCheckDateTime);
    });
  }

  // ---------------------------------------------------------------------------------------------
  // Writing
  // ---------------------------------------------------------------------------------------------

  @NonNull
  private static VesStatusResult _result (@NonNull final EVesStatusOperation eOperation,
                                          @NonNull final EVesStatusOutcome eOutcome,
                                          @NonNull final String sMessage,
                                          @Nullable final String sRepositoryID,
                                          @Nullable final String sVESID,
                                          @NonNull final ICommonsList <String> aDetails)
  {
    return new VesStatusResult (eOperation, eOutcome, sMessage, sRepositoryID, sVESID, aDetails);
  }

  @NonNull
  private static String _nullToEmpty (@Nullable final String s)
  {
    return s == null ? "" : s;
  }

  private static void _audit (@NonNull final VesStatusResult aResult)
  {
    // No free text of the user and no details (they may contain content of the file) in the audit
    final Object [] aArgs = { _nullToEmpty (aResult.getRepositoryID ()),
                              _nullToEmpty (aResult.getVESID ()),
                              aResult.getOperation ().getID (),
                              aResult.getOutcome ().name () };
    if (aResult.isSuccess ())
      AuditHelper.onAuditExecuteSuccess (AUDIT_ACTION, aArgs);
    else
      AuditHelper.onAuditExecuteFailure (AUDIT_ACTION, aArgs);
  }

  @NonNull
  private static String _getChangeText (@NonNull final EVesStatusOperation eOperation, final boolean bChanged)
  {
    return switch (eOperation)
    {
      case ADD_STATUS -> "The status was uploaded";
      case DEPRECATE -> bChanged ? "The VES was marked as deprecated" : "The VES was already deprecated";
      case REVERT_DEPRECATION -> bChanged ? "The deprecation of the VES was reverted" : "The VES was not deprecated";
      case VALIDITY -> bChanged ? "The validity dates of the VES were updated"
                                : "The VES already had the provided validity dates";
    };
  }

  private static boolean _isWritable (@NonNull final RepositoryEntry aEntry)
  {
    return aEntry.getWritable () != ERepositoryAccess.NO && aEntry.getStorage ().getRepoStorage ().canWrite ();
  }

  @NonNull
  private static String _getNotWritableMessage (@NonNull final RepositoryEntry aEntry)
  {
    return aEntry.isWritableConfigured () ? "The repository '" +
                                            aEntry.getID () +
                                            "' cannot be written (see the repository page)"
                                          : "The repository '" +
                                            aEntry.getID () +
                                            "' is read-only (it is not configured as writable)";
  }

  /**
   * Run a change of the status of a VES under the write lock of the repository. Never throws, but
   * always audits.
   */
  @NonNull
  private VesStatusResult _change (@NonNull final EVesStatusOperation eOperation,
                                   @Nullable final String sRepositoryID,
                                   @Nullable final String sVESIDInput,
                                   @Nullable final String sAuthor,
                                   @NonNull final IStatusChange aChange)
  {
    final ICommonsList <String> aDetails = new CommonsArrayList <> ();
    VesStatusResult ret;
    DVRCoordinate aVESID = null;
    String sParseError = null;
    try
    {
      aVESID = UploadHelper.parseStaticCoordinate (sVESIDInput);
    }
    catch (final IllegalArgumentException ex)
    {
      sParseError = ex.getMessage ();
    }

    try
    {
      if (aVESID == null)
        ret = _result (eOperation, EVesStatusOutcome.REFUSED, sParseError, sRepositoryID, null, aDetails);
      else
        if (StringHelper.isEmpty (sAuthor) || sAuthor.isBlank ())
          ret = _result (eOperation,
                         EVesStatusOutcome.REFUSED,
                         "The author of the change must not be empty",
                         sRepositoryID,
                         aVESID.getAsSingleID (),
                         aDetails);
        else
        {
          final DVRCoordinate aFinalVESID = aVESID;
          ret = m_aRegistry.withWriteAccess (sRepositoryID,
                                             m_nLockTimeoutMillis,
                                             aEntry -> _changeLocked (eOperation,
                                                                      aEntry,
                                                                      aFinalVESID,
                                                                      sAuthor.trim (),
                                                                      aChange,
                                                                      aDetails));
        }
    }
    catch (final RepositoryAccessException ex)
    {
      ret = _result (eOperation,
                     ex.getReason () == RepositoryAccessException.EReason.BUSY ? EVesStatusOutcome.BUSY
                                                                               : EVesStatusOutcome.NOT_WRITABLE,
                     ex.getMessage (),
                     sRepositoryID,
                     aVESID.getAsSingleID (),
                     aDetails);
    }
    catch (final RuntimeException ex)
    {
      LOGGER.error ("Unexpected error in the VES status operation '" +
                    eOperation.getID () +
                    "': " +
                    ex.getClass ().getName () +
                    " - " +
                    ex.getMessage ());
      ret = _result (eOperation,
                     EVesStatusOutcome.ERROR,
                     "An unexpected error occurred",
                     sRepositoryID,
                     aVESID == null ? null : aVESID.getAsSingleID (),
                     aDetails);
    }
    _audit (ret);
    return ret;
  }

  @NonNull
  private static VesStatusResult _changeLocked (@NonNull final EVesStatusOperation eOperation,
                                                @NonNull final RepositoryEntry aEntry,
                                                @NonNull final DVRCoordinate aVESID,
                                                @NonNull final String sAuthor,
                                                @NonNull final IStatusChange aChange,
                                                @NonNull final ICommonsList <String> aDetails)
  {
    final String sRepoID = aEntry.getID ();
    final String sVESIDString = aVESID.getAsSingleID ();
    if (!_isWritable (aEntry))
      return _result (eOperation,
                      EVesStatusOutcome.NOT_WRITABLE,
                      _getNotWritableMessage (aEntry),
                      sRepoID,
                      sVESIDString,
                      aDetails);

    final IRepoStorageWithToc aStorage = aEntry.getStorage ().getRepoStorage ();
    // Checked upfront for a clear message - the PhiveUploader would throw an exception
    if (!aStorage.exists (RepoStorageKeyOfArtefact.of (aVESID, VESLoader.FILE_EXT_VES)))
      return _result (eOperation,
                      EVesStatusOutcome.REFUSED,
                      "The VES '" + sVESIDString + "' does not exist in the repository '" + sRepoID + "'",
                      sRepoID,
                      sVESIDString,
                      aDetails);

    final PhiveUploader aUploader = new PhiveUploader (new ScubaUploader (aStorage)).setAuthor (sAuthor);
    final EChange eChange;
    try
    {
      eChange = aChange.change (aEntry, aVESID, aUploader, aDetails);
    }
    catch (final IllegalArgumentException | IllegalStateException ex)
    {
      // The message is the one of the library or of the ValueEnforcer - the details are in the log
      LOGGER.warn ("The VES status operation '" +
                   eOperation.getID () +
                   "' on '" +
                   sVESIDString +
                   "' in repository '" +
                   sRepoID +
                   "' was refused: " +
                   ex.getMessage ());
      return _result (eOperation,
                      EVesStatusOutcome.REFUSED,
                      "The operation was refused: " + ex.getMessage (),
                      sRepoID,
                      sVESIDString,
                      aDetails);
    }
    catch (final RuntimeException ex)
    {
      LOGGER.error ("Failed to change the status of '" +
                    sVESIDString +
                    "' in repository '" +
                    sRepoID +
                    "': " +
                    ex.getClass ().getName () +
                    " - " +
                    ex.getMessage ());
      return _result (eOperation,
                      EVesStatusOutcome.ERROR,
                      "Writing to the repository failed",
                      sRepoID,
                      sVESIDString,
                      aDetails);
    }
    if (eChange == null)
      return _result (eOperation,
                      EVesStatusOutcome.REFUSED,
                      aDetails.isEmpty () ? "The operation was refused" : aDetails.getFirstOrNull (),
                      sRepoID,
                      sVESIDString,
                      new CommonsArrayList <> ());

    LOGGER.info ("VES status operation '" +
                 eOperation.getID () +
                 "' on '" +
                 sVESIDString +
                 "' in repository '" +
                 sRepoID +
                 "': " +
                 (eChange.isChanged () ? "changed" : "unchanged"));
    return _result (eOperation,
                    eChange.isChanged () ? EVesStatusOutcome.CHANGED : EVesStatusOutcome.UNCHANGED,
                    _getChangeText (eOperation, eChange.isChanged ()) + " ('" + sVESIDString + "')",
                    sRepoID,
                    sVESIDString,
                    new CommonsArrayList <> ());
  }

  /**
   * Mark a VES as deprecated, like <code>ves deprecate</code>. An already deprecated VES is not
   * changed.
   *
   * @param sRepositoryID
   *        The repository ID. May be <code>null</code>.
   * @param sVESID
   *        The VESID of the VES to deprecate. May be <code>null</code>.
   * @param sReason
   *        The optional deprecation reason. May be <code>null</code>.
   * @param sReplacementVESID
   *        The optional VESID that replaces the deprecated one. It must exist in the repository.
   *        May be <code>null</code>.
   * @param sAuthor
   *        The author recorded in the history of the status. May be <code>null</code> (then the
   *        operation is refused).
   * @return The result. Never <code>null</code>.
   */
  @NonNull
  public VesStatusResult deprecate (@Nullable final String sRepositoryID,
                                    @Nullable final String sVESID,
                                    @Nullable final String sReason,
                                    @Nullable final String sReplacementVESID,
                                    @Nullable final String sAuthor)
  {
    final boolean bHasReplacement = StringHelper.isNotEmpty (sReplacementVESID) && !sReplacementVESID.isBlank ();
    final DVRCoordinate aReplacement;
    if (bHasReplacement)
    {
      try
      {
        aReplacement = UploadHelper.parseStaticCoordinate (sReplacementVESID);
      }
      catch (final IllegalArgumentException ex)
      {
        final VesStatusResult ret = _result (EVesStatusOperation.DEPRECATE,
                                             EVesStatusOutcome.REFUSED,
                                             "The replacement: " + ex.getMessage (),
                                             sRepositoryID,
                                             sVESID,
                                             new CommonsArrayList <> ());
        _audit (ret);
        return ret;
      }
    }
    else
      aReplacement = null;

    return _change (EVesStatusOperation.DEPRECATE,
                    sRepositoryID,
                    sVESID,
                    sAuthor,
                    (aEntry, aVESID, aUploader, aDetails) -> {
                      if (aReplacement != null &&
                          !aEntry.getStorage ()
                                 .getRepoStorage ()
                                 .exists (RepoStorageKeyOfArtefact.of (aReplacement, VESLoader.FILE_EXT_VES)))
                      {
                        aDetails.add ("The replacement VES '" +
                                      aReplacement.getAsSingleID () +
                                      "' does not exist in the repository '" +
                                      aEntry.getID () +
                                      "'");
                        return null;
                      }
                      return aUploader.setVESDeprecated (aVESID,
                                                         StringHelper.isEmpty (sReason) || sReason.isBlank () ? null
                                                                                                              : sReason.trim (),
                                                         aReplacement);
                    });
  }

  /**
   * Revert the deprecation of a VES, like <code>ves undeprecate</code>. The deprecation reason and
   * the replacement are removed. A VES that is not deprecated is not changed.
   *
   * @param sRepositoryID
   *        The repository ID. May be <code>null</code>.
   * @param sVESID
   *        The VESID. May be <code>null</code>.
   * @param sAuthor
   *        The author recorded in the history of the status. May be <code>null</code> (then the
   *        operation is refused).
   * @return The result. Never <code>null</code>.
   */
  @NonNull
  public VesStatusResult revertDeprecation (@Nullable final String sRepositoryID,
                                            @Nullable final String sVESID,
                                            @Nullable final String sAuthor)
  {
    return _change (EVesStatusOperation.REVERT_DEPRECATION,
                    sRepositoryID,
                    sVESID,
                    sAuthor,
                    (aEntry, aVESID, aUploader, aDetails) -> aUploader.setVESNotDeprecated (aVESID));
  }

  /**
   * Set the validity dates of a VES, like <code>ves validity</code>. If only one date is provided,
   * the other one is kept.
   *
   * @param sRepositoryID
   *        The repository ID. May be <code>null</code>.
   * @param sVESID
   *        The VESID. May be <code>null</code>.
   * @param aValidFrom
   *        The start of the validity. May be <code>null</code> if the end is provided.
   * @param aValidTo
   *        The end of the validity. May be <code>null</code> if the start is provided.
   * @param sAuthor
   *        The author recorded in the history of the status. May be <code>null</code> (then the
   *        operation is refused).
   * @return The result. Never <code>null</code>.
   */
  @NonNull
  public VesStatusResult setValidity (@Nullable final String sRepositoryID,
                                      @Nullable final String sVESID,
                                      @Nullable final OffsetDateTime aValidFrom,
                                      @Nullable final OffsetDateTime aValidTo,
                                      @Nullable final String sAuthor)
  {
    // Same checks as the CLI, before the repository is opened
    String sError = null;
    if (aValidFrom == null && aValidTo == null)
      sError = "At least one of the start and the end of the validity is required";
    else
      if (aValidFrom != null && aValidTo != null && aValidFrom.isAfter (aValidTo))
        sError = "The start of the validity must not be after its end";
    if (sError != null)
    {
      final VesStatusResult ret = _result (EVesStatusOperation.VALIDITY,
                                           EVesStatusOutcome.REFUSED,
                                           sError,
                                           sRepositoryID,
                                           sVESID,
                                           new CommonsArrayList <> ());
      _audit (ret);
      return ret;
    }

    return _change (EVesStatusOperation.VALIDITY,
                    sRepositoryID,
                    sVESID,
                    sAuthor,
                    (aEntry, aVESID, aUploader, aDetails) -> aUploader.setVESValidityDate (aVESID,
                                                                                           aValidFrom,
                                                                                           aValidTo));
  }

  /**
   * Upload a VES status file, like <code>ves add-status FILE</code>. The coordinate is taken from
   * the file. The VES must exist in the repository and must not have a status yet: use the other
   * operations to change an existing status. The file is checked like the CLI does (XSD,
   * consistency of the deprecation, the replacement exists) and stored in the normalised form of
   * the library.
   *
   * @param sRepositoryID
   *        The repository ID. May be <code>null</code>.
   * @param nSize
   *        The announced size of the file in bytes.
   * @param aContentSupplier
   *        The supplier of the content of the file. May not be <code>null</code>.
   * @param sExpectedSha256
   *        The optional expected SHA-256 hash value of the file (hex). May be <code>null</code>.
   * @return The result. Never <code>null</code>.
   */
  @NonNull
  public VesStatusResult addStatus (@Nullable final String sRepositoryID,
                                    final long nSize,
                                    @NonNull final IThrowingSupplier <byte [], IOException> aContentSupplier,
                                    @Nullable final String sExpectedSha256)
  {
    ValueEnforcer.notNull (aContentSupplier, "ContentSupplier");
    final ICommonsList <String> aDetails = new CommonsArrayList <> ();
    VesStatusResult ret;
    DVRCoordinate aVESID = null;
    try
    {
      ret = null;
      final EVesStatusOperation eOp = EVesStatusOperation.ADD_STATUS;

      // Size first, so that nothing of a too large file is read
      if (nSize > m_nMaxSize)
        ret = _result (eOp,
                       EVesStatusOutcome.TOO_LARGE,
                       "The file has " + nSize + " bytes but at most " + m_nMaxSize + " bytes are allowed",
                       sRepositoryID,
                       null,
                       aDetails);

      byte [] aContent = null;
      if (ret == null)
      {
        try
        {
          aContent = aContentSupplier.get ();
        }
        catch (final IOException | RuntimeException ex)
        {
          LOGGER.warn ("Failed to read the status file to upload: " +
                       ex.getClass ().getName () +
                       " - " +
                       ex.getMessage ());
          ret = _result (eOp, EVesStatusOutcome.ERROR, "The file could not be read", sRepositoryID, null, aDetails);
        }
      }

      // Don't trust the announced size
      if (ret == null && aContent.length > m_nMaxSize)
        ret = _result (eOp,
                       EVesStatusOutcome.TOO_LARGE,
                       "The file has " + aContent.length + " bytes but at most " + m_nMaxSize + " bytes are allowed",
                       sRepositoryID,
                       null,
                       aDetails);

      if (ret == null)
      {
        final String sSha256 = UploadHelper.getSha256Hex (aContent);
        if (!UploadHelper.isSha256Matching (sSha256, sExpectedSha256))
          ret = _result (eOp,
                         EVesStatusOutcome.HASH_MISMATCH,
                         "The SHA-256 hash value of the file is " +
                                                          sSha256 +
                                                          " but " +
                                                          sExpectedSha256.trim () +
                                                          " was expected",
                         sRepositoryID,
                         null,
                         aDetails);
      }

      VesStatusType aStatus = null;
      if (ret == null)
      {
        final ErrorList aErrorList = new ErrorList ();
        final VESStatus1Marshaller aMarshaller = new VESStatus1Marshaller ();
        // Avoid logging - the errors are collected in the error list instead
        aMarshaller.readExceptionCallbacks ().removeAll ();
        aStatus = aMarshaller.setCollectErrors (aErrorList).read (aContent);
        if (aStatus == null)
        {
          aErrorList.forEach (x -> aDetails.add (x.getAsStringLocaleIndepdent ()));
          ret = _result (eOp,
                         EVesStatusOutcome.REFUSED,
                         "The file cannot be read as a VES status",
                         sRepositoryID,
                         null,
                         aDetails);
        }
      }

      if (ret == null)
      {
        // Same as the CLI: group ID, artifact ID and version of the file, the version must be
        // static
        final DVRVersion aVersion = DVRVersion.parseOrNull (aStatus.getVersion ());
        if (aVersion != null && aVersion.isStaticVersion ())
        {
          try
          {
            aVESID = new DVRCoordinate (aStatus.getGroupId (), aStatus.getArtifactId (), aVersion);
          }
          catch (final IllegalArgumentException ex)
          {
            aVESID = null;
          }
        }
        if (aVESID == null)
          ret = _result (eOp,
                         EVesStatusOutcome.REFUSED,
                         "The status file has no valid VESID with a static version",
                         sRepositoryID,
                         null,
                         aDetails);
      }

      if (ret == null)
      {
        final DVRCoordinate aFinalVESID = aVESID;
        final VesStatusType aFinalStatus = aStatus;
        final byte [] aFinalContent = aContent;
        ret = m_aRegistry.withWriteAccess (sRepositoryID,
                                           m_nLockTimeoutMillis,
                                           aEntry -> _addStatusLocked (aEntry,
                                                                       aFinalVESID,
                                                                       aFinalStatus,
                                                                       aFinalContent,
                                                                       aDetails));
      }
    }
    catch (final RepositoryAccessException ex)
    {
      ret = _result (EVesStatusOperation.ADD_STATUS,
                     ex.getReason () == RepositoryAccessException.EReason.BUSY ? EVesStatusOutcome.BUSY
                                                                               : EVesStatusOutcome.NOT_WRITABLE,
                     ex.getMessage (),
                     sRepositoryID,
                     aVESID == null ? null : aVESID.getAsSingleID (),
                     aDetails);
    }
    catch (final RuntimeException ex)
    {
      LOGGER.error ("Unexpected error in the VES status operation 'add-status': " +
                    ex.getClass ().getName () +
                    " - " +
                    ex.getMessage ());
      ret = _result (EVesStatusOperation.ADD_STATUS,
                     EVesStatusOutcome.ERROR,
                     "An unexpected error occurred",
                     sRepositoryID,
                     aVESID == null ? null : aVESID.getAsSingleID (),
                     aDetails);
    }
    _audit (ret);
    return ret;
  }

  @NonNull
  private static VesStatusResult _addStatusLocked (@NonNull final RepositoryEntry aEntry,
                                                   @NonNull final DVRCoordinate aVESID,
                                                   @NonNull final VesStatusType aStatus,
                                                   @NonNull final byte [] aContent,
                                                   @NonNull final ICommonsList <String> aDetails)
  {
    final EVesStatusOperation eOp = EVesStatusOperation.ADD_STATUS;
    final String sRepoID = aEntry.getID ();
    final String sVESIDString = aVESID.getAsSingleID ();
    if (!_isWritable (aEntry))
      return _result (eOp,
                      EVesStatusOutcome.NOT_WRITABLE,
                      _getNotWritableMessage (aEntry),
                      sRepoID,
                      sVESIDString,
                      aDetails);

    final IRepoStorageWithToc aStorage = aEntry.getStorage ().getRepoStorage ();
    if (!aStorage.exists (RepoStorageKeyOfArtefact.of (aVESID, VESLoader.FILE_EXT_VES)))
      return _result (eOp,
                      EVesStatusOutcome.REFUSED,
                      "The VES '" + sVESIDString + "' does not exist in the repository '" + sRepoID + "'",
                      sRepoID,
                      sVESIDString,
                      aDetails);

    // The status files are mutable, but an uploaded file would replace the history of the existing
    // one
    if (aStorage.exists (RepoStorageKeyOfArtefact.of (aVESID, VESLoader.FILE_EXT_STATUS)))
      return _result (eOp,
                      EVesStatusOutcome.REFUSED,
                      "The VES '" +
                                                 sVESIDString +
                                                 "' already has a status. Use the operations deprecate, revert deprecation or validity to change it - they keep the history",
                      sRepoID,
                      sVESIDString,
                      aDetails);

    try
    {
      // Checked as it is, like the CLI does
      if (!UploadService.validateContent (new UploadContentValidator (aStorage),
                                          VESLoader.FILE_EXT_STATUS,
                                          aContent,
                                          aDetails))
        return _result (eOp,
                        EVesStatusOutcome.REFUSED,
                        "The status file is not valid - nothing was uploaded",
                        sRepoID,
                        sVESIDString,
                        aDetails);

      final PhiveUploader aUploader = new PhiveUploader (new ScubaUploader (aStorage));
      final EChange eChange = aUploader.addVESStatus (aStatus);
      if (eChange.isUnchanged ())
        return _result (eOp,
                        EVesStatusOutcome.ERROR,
                        "The status file could not be stored",
                        sRepoID,
                        sVESIDString,
                        aDetails);
    }
    catch (final RepoKeyAlreadyInUseException ex)
    {
      // Someone else (outside of this application) wrote it in the meantime
      return _result (eOp,
                      EVesStatusOutcome.REFUSED,
                      "The status of '" + sVESIDString + "' was created in the meantime",
                      sRepoID,
                      sVESIDString,
                      aDetails);
    }
    catch (final ScubaException ex)
    {
      return _result (eOp,
                      EVesStatusOutcome.REFUSED,
                      "The status file was refused: " + ex.getMessage (),
                      sRepoID,
                      sVESIDString,
                      aDetails);
    }
    catch (final IOException | RuntimeException ex)
    {
      LOGGER.error ("Failed to write the status of '" +
                    sVESIDString +
                    "' to repository '" +
                    sRepoID +
                    "': " +
                    ex.getClass ().getName () +
                    " - " +
                    ex.getMessage ());
      return _result (eOp,
                      EVesStatusOutcome.ERROR,
                      "Writing to the repository failed",
                      sRepoID,
                      sVESIDString,
                      aDetails);
    }
    LOGGER.info ("Uploaded the status of '" + sVESIDString + "' to repository '" + sRepoID + "'");
    return _result (eOp,
                    EVesStatusOutcome.CHANGED,
                    "The status of '" + sVESIDString + "' was uploaded",
                    sRepoID,
                    sVESIDString,
                    new CommonsArrayList <> ());
  }
}
