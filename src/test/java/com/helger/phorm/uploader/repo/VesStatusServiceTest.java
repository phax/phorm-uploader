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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.helger.config.ConfigFactory;
import com.helger.datetime.helper.PDTFactory;
import com.helger.diver.api.coord.DVRCoordinate;
import com.helger.phive.ves.engine.load.VESLoaderPseudoVersionResolver;
import com.helger.phive.ves.model.v1.VES1Marshaller;
import com.helger.phive.ves.model.v1.VESStatus1Marshaller;
import com.helger.phive.ves.v10.VesStatusHistoryItemType;
import com.helger.phive.ves.v10.VesStatusHistoryType;
import com.helger.phive.ves.v10.VesStatusType;
import com.helger.phive.ves.v10.VesType;
import com.helger.photon.audit.AbstractAuditor;
import com.helger.photon.audit.AuditHelper;
import com.helger.photon.audit.IAuditItem;
import com.helger.photon.audit.IAuditor;
import com.helger.scuba.phive.upload.PhiveUploader;
import com.helger.scuba.upload.ScubaUploader;

/**
 * Test class for class {@link VesStatusService} on a temporary copy of the example repository.
 *
 * @author Philip Helger
 */
public final class VesStatusServiceTest
{
  private static final String REPO = "rw";
  private static final long MAX_SIZE = 1_000_000;
  private static final long LOCK_TIMEOUT = 5_000;
  private static final String ORDER = "com.example:order:1";
  private static final String ORDER_RULES = "com.example:order-rules:1";
  private static final String AUTHOR = "alice@example.org";

  @TempDir
  private Path m_aTempDir;

  private Path m_aRepoDir;
  private RepositoryRegistry m_aRegistry;
  private VesStatusService m_aService;
  private IAuditor m_aOldAuditor;
  private final List <IAuditItem> m_aAuditItems = new ArrayList <> ();

  @BeforeEach
  public void setUp () throws IOException
  {
    m_aRepoDir = m_aTempDir.resolve ("repo");
    TestRepositories.copyExampleRepository (m_aRepoDir);
    m_aRegistry = _createRegistry (REPO, m_aRepoDir, true);
    m_aService = new VesStatusService (m_aRegistry, MAX_SIZE, LOCK_TIMEOUT);

    // Record the audit
    m_aOldAuditor = AuditHelper.getAuditor ();
    AuditHelper.setAuditor (new AbstractAuditor ( () -> "test-user")
    {
      @Override
      protected void handleAuditItem (final IAuditItem aAuditItem)
      {
        synchronized (m_aAuditItems)
        {
          m_aAuditItems.add (aAuditItem);
        }
      }
    });
  }

  @AfterEach
  public void tearDown () throws Exception
  {
    AuditHelper.setAuditor (m_aOldAuditor);
    m_aRegistry.onBeforeDestroy (null);
  }

  private RepositoryRegistry _createRegistry (final String sID, final Path aDir, final boolean bWritable) throws IOException
  {
    final Path aConfig = m_aTempDir.resolve ("repositories-" + sID + ".xml");
    TestRepositories.writeConfig (aConfig, sID, aDir, bWritable);
    return new RepositoryRegistry (RepositoryLoader.load (aConfig.toString (), ConfigFactory.getDefaultConfig ()),
                                   () -> RepositoryLoader.load (aConfig.toString (),
                                                                ConfigFactory.getDefaultConfig ()));
  }

  private Path _file (final Path aBase, final String sArtifact, final String sVersion, final String sExt)
  {
    return aBase.resolve ("com/example/" + sArtifact + "/" + sVersion + "/" + sArtifact + "-" + sVersion + sExt);
  }

  private Path _status (final String sArtifact, final String sVersion)
  {
    return _file (m_aRepoDir, sArtifact, sVersion, ".status");
  }

  private static VesStatusType _readStatus (final Path aFile)
  {
    final VesStatusType ret = new VESStatus1Marshaller ().read (aFile);
    assertNotNull (ret, aFile.toString ());
    return ret;
  }

  private static byte [] _serialize (final VesStatusType aStatus)
  {
    final byte [] ret = new VESStatus1Marshaller ().getAsBytes (aStatus);
    assertNotNull (ret);
    return ret;
  }

  private static VesStatusType _createStatus (final String sGroup, final String sArtifact, final String sVersion)
  {
    final VesStatusType ret = new VesStatusType ();
    ret.setGroupId (sGroup);
    ret.setArtifactId (sArtifact);
    ret.setVersion (sVersion);
    ret.setStatusLastModified (PDTFactory.getCurrentXMLOffsetDateTimeUTC ());
    final VesStatusHistoryType aHistory = new VesStatusHistoryType ();
    final VesStatusHistoryItemType aItem = new VesStatusHistoryItemType ();
    aItem.setChangeDateTime (PDTFactory.getCurrentXMLOffsetDateTimeUTC ());
    aItem.setAuthor ("uploaded-file");
    aItem.setValue ("Initial status");
    aHistory.addHistoryItem (aItem);
    ret.setHistory (aHistory);
    return ret;
  }

  private VesStatusResult _deprecate (final String sVESID, final String sReason, final String sReplacement)
  {
    return m_aService.deprecate (REPO, sVESID, sReason, sReplacement, AUTHOR);
  }

  @Test
  public void testReadWithoutStatus () throws Exception
  {
    final VesStatusInfo aInfo = m_aService.readStatus (REPO, ORDER);
    assertTrue (aInfo.isVESExisting ());
    assertFalse (aInfo.isStatusExisting ());
    assertFalse (aInfo.isDeprecated ());
    assertNull (aInfo.getValidFrom ());
    assertNull (aInfo.getValidTo ());
    assertTrue (aInfo.getAllHistory ().isEmpty ());
    assertNull (aInfo.getWarning ());

    // A VES that does not exist
    final VesStatusInfo aMissing = m_aService.readStatus (REPO, "com.example:order:99");
    assertFalse (aMissing.isVESExisting ());
    assertFalse (aMissing.isStatusExisting ());

    assertThrows (IllegalArgumentException.class, () -> m_aService.readStatus (REPO, "nonsense"));
    // A pseudo version is not a VES
    assertThrows (IllegalArgumentException.class, () -> m_aService.readStatus (REPO, "com.example:order:latest"));
    assertThrows (RepositoryAccessException.class, () -> m_aService.readStatus ("nope", ORDER));
  }

  @Test
  public void testDeprecateAndRevertDeprecation () throws Exception
  {
    final byte [] aVESBefore = Files.readAllBytes (_file (m_aRepoDir, "order", "1", ".ves"));
    final byte [] aVESHashBefore = Files.readAllBytes (_file (m_aRepoDir, "order", "1", ".ves.sha256"));

    VesStatusResult aResult = _deprecate (ORDER, "Replaced by the rules", ORDER_RULES);
    assertEquals (EVesStatusOutcome.CHANGED, aResult.getOutcome (), aResult.getMessage ());
    assertEquals (EVesStatusOperation.DEPRECATE, aResult.getOperation ());
    assertEquals (ORDER, aResult.getVESID ());
    assertTrue (Files.exists (_status ("order", "1")));
    assertTrue (Files.exists (_file (m_aRepoDir, "order", "1", ".status.sha256")));

    // The file
    VesStatusType aStatus = _readStatus (_status ("order", "1"));
    assertTrue (aStatus.isDeprecated ().booleanValue ());
    assertEquals ("Replaced by the rules", aStatus.getDeprecationReason ());
    assertEquals ("order-rules", aStatus.getReplacement ().getArtifactId ());
    assertEquals (1, aStatus.getHistory ().getHistoryItemCount ());
    assertEquals (AUTHOR, aStatus.getHistory ().getHistoryItemAtIndex (0).getAuthor ());
    assertEquals ("Marked as deprecated", aStatus.getHistory ().getHistoryItemAtIndex (0).getValue ());

    // The view
    VesStatusInfo aInfo = m_aService.readStatus (REPO, ORDER);
    assertTrue (aInfo.isStatusExisting ());
    assertTrue (aInfo.isDeprecated ());
    assertEquals ("Replaced by the rules", aInfo.getDeprecationReason ());
    assertEquals (ORDER_RULES, aInfo.getReplacementVESID ());
    assertEquals (1, aInfo.getAllHistory ().size ());
    assertEquals (AUTHOR, aInfo.getAllHistory ().get (0).getAuthor ());
    assertNull (aInfo.getWarning ());

    // Again: nothing changes, as in the CLI no error
    final byte [] aStatusBytes = Files.readAllBytes (_status ("order", "1"));
    aResult = _deprecate (ORDER, null, null);
    assertEquals (EVesStatusOutcome.UNCHANGED, aResult.getOutcome (), aResult.getMessage ());
    assertTrue (aResult.isSuccess ());
    assertArrayEquals (aStatusBytes, Files.readAllBytes (_status ("order", "1")));

    // Revert: the validator of the status accepts deprecated=false
    aResult = m_aService.revertDeprecation (REPO, ORDER, "bob@example.org");
    assertEquals (EVesStatusOutcome.CHANGED, aResult.getOutcome (), aResult.getMessage ());
    assertEquals (EVesStatusOperation.REVERT_DEPRECATION, aResult.getOperation ());
    aStatus = _readStatus (_status ("order", "1"));
    assertFalse (aStatus.isDeprecated ().booleanValue ());
    assertNull (aStatus.getDeprecationReason ());
    assertNull (aStatus.getReplacement ());
    assertEquals (2, aStatus.getHistory ().getHistoryItemCount ());
    assertEquals ("bob@example.org", aStatus.getHistory ().getHistoryItemAtIndex (1).getAuthor ());
    assertEquals ("Deprecation reverted", aStatus.getHistory ().getHistoryItemAtIndex (1).getValue ());
    aInfo = m_aService.readStatus (REPO, ORDER);
    assertFalse (aInfo.isDeprecated ());
    assertNull (aInfo.getReplacementVESID ());
    assertEquals (2, aInfo.getAllHistory ().size ());

    // Reverting again changes nothing
    aResult = m_aService.revertDeprecation (REPO, ORDER, AUTHOR);
    assertEquals (EVesStatusOutcome.UNCHANGED, aResult.getOutcome (), aResult.getMessage ());

    // The VES itself is never touched
    assertArrayEquals (aVESBefore, Files.readAllBytes (_file (m_aRepoDir, "order", "1", ".ves")));
    assertArrayEquals (aVESHashBefore, Files.readAllBytes (_file (m_aRepoDir, "order", "1", ".ves.sha256")));
  }

  @Test
  public void testRevertWithoutStatusCreatesNothing () throws Exception
  {
    final VesStatusResult aResult = m_aService.revertDeprecation (REPO, ORDER_RULES, AUTHOR);
    assertEquals (EVesStatusOutcome.UNCHANGED, aResult.getOutcome (), aResult.getMessage ());
    assertFalse (Files.exists (_status ("order-rules", "1")));
  }

  @Test
  public void testRefusals () throws Exception
  {
    // The VES does not exist in the repository (e.g. a built-in one): nothing is written
    VesStatusResult aResult = _deprecate ("com.example:order:99", null, null);
    assertEquals (EVesStatusOutcome.REFUSED, aResult.getOutcome ());
    assertFalse (aResult.isSuccess ());
    assertTrue (aResult.getMessage ().contains ("does not exist"), aResult.getMessage ());
    assertFalse (Files.exists (m_aRepoDir.resolve ("com/example/order/99")));
    assertEquals (EVesStatusOutcome.REFUSED,
                  m_aService.revertDeprecation (REPO, "com.example:other:1", AUTHOR).getOutcome ());
    assertEquals (EVesStatusOutcome.REFUSED,
                  m_aService.setValidity (REPO, "com.example:other:1", OffsetDateTime.now (), null, AUTHOR)
                            .getOutcome ());

    // The replacement must exist in the repository
    aResult = _deprecate (ORDER, "x", "com.example:nope:1");
    assertEquals (EVesStatusOutcome.REFUSED, aResult.getOutcome ());
    assertTrue (aResult.getMessage ().contains ("does not exist"), aResult.getMessage ());
    // The replacement must be a VESID
    assertEquals (EVesStatusOutcome.REFUSED, _deprecate (ORDER, "x", "nonsense").getOutcome ());
    assertEquals (EVesStatusOutcome.REFUSED, _deprecate (ORDER, "x", "com.example:order-rules:latest").getOutcome ());
    assertFalse (Files.exists (_status ("order", "1")));

    // VESID and author
    assertEquals (EVesStatusOutcome.REFUSED, _deprecate ("nonsense", null, null).getOutcome ());
    assertEquals (EVesStatusOutcome.REFUSED, _deprecate ("com.example:order:latest", null, null).getOutcome ());
    assertEquals (EVesStatusOutcome.REFUSED, _deprecate (null, null, null).getOutcome ());
    assertEquals (EVesStatusOutcome.REFUSED, m_aService.deprecate (REPO, ORDER, null, null, null).getOutcome ());
    assertEquals (EVesStatusOutcome.REFUSED, m_aService.deprecate (REPO, ORDER, null, null, "  ").getOutcome ());
    assertFalse (Files.exists (_status ("order", "1")));

    // Unknown repository
    assertEquals (EVesStatusOutcome.NOT_WRITABLE,
                  m_aService.deprecate ("nope", ORDER, null, null, AUTHOR).getOutcome ());
  }

  @Test
  public void testReadOnlyRepository () throws Exception
  {
    final Path aROCopy = m_aTempDir.resolve ("ro");
    TestRepositories.copyExampleRepository (aROCopy);
    final RepositoryRegistry aRO = _createRegistry ("ro", aROCopy, false);
    try
    {
      final VesStatusService aService = new VesStatusService (aRO, MAX_SIZE, LOCK_TIMEOUT);
      assertEquals (EVesStatusOutcome.NOT_WRITABLE,
                    aService.deprecate ("ro", ORDER, null, null, AUTHOR).getOutcome ());
      assertEquals (EVesStatusOutcome.NOT_WRITABLE,
                    aService.revertDeprecation ("ro", ORDER, AUTHOR).getOutcome ());
      assertEquals (EVesStatusOutcome.NOT_WRITABLE,
                    aService.setValidity ("ro", ORDER, OffsetDateTime.now (), null, AUTHOR).getOutcome ());
      assertFalse (Files.exists (_file (aROCopy, "order", "1", ".status")));
      // Reading is possible
      assertTrue (aService.readStatus ("ro", ORDER).isVESExisting ());
    }
    finally
    {
      aRO.onBeforeDestroy (null);
    }
  }

  @Test
  public void testValidity () throws Exception
  {
    final OffsetDateTime aFrom = OffsetDateTime.parse ("2026-01-01T00:00:00Z");
    final OffsetDateTime aTo = OffsetDateTime.parse ("2026-12-31T23:59:59Z");

    VesStatusResult aResult = m_aService.setValidity (REPO, ORDER, aFrom, aTo, AUTHOR);
    assertEquals (EVesStatusOutcome.CHANGED, aResult.getOutcome (), aResult.getMessage ());
    assertEquals (EVesStatusOperation.VALIDITY, aResult.getOperation ());
    VesStatusType aStatus = _readStatus (_status ("order", "1"));
    assertEquals (aFrom, aStatus.getValidFrom ().toOffsetDateTime ());
    assertEquals (aTo, aStatus.getValidTo ().toOffsetDateTime ());
    assertEquals ("Updated validity dates", aStatus.getHistory ().getHistoryItemAtIndex (0).getValue ());

    VesStatusInfo aInfo = m_aService.readStatus (REPO, ORDER);
    assertEquals (aFrom, aInfo.getValidFrom ());
    assertEquals (aTo, aInfo.getValidTo ());

    // The same again
    aResult = m_aService.setValidity (REPO, ORDER, aFrom, aTo, AUTHOR);
    assertEquals (EVesStatusOutcome.UNCHANGED, aResult.getOutcome (), aResult.getMessage ());

    // Only one date: the other is kept
    final OffsetDateTime aNewTo = OffsetDateTime.parse ("2027-06-30T00:00:00Z");
    aResult = m_aService.setValidity (REPO, ORDER, null, aNewTo, AUTHOR);
    assertEquals (EVesStatusOutcome.CHANGED, aResult.getOutcome (), aResult.getMessage ());
    aInfo = m_aService.readStatus (REPO, ORDER);
    assertEquals (aFrom, aInfo.getValidFrom ());
    assertEquals (aNewTo, aInfo.getValidTo ());
    assertEquals (2, aInfo.getAllHistory ().size ());

    // The resulting dates must be in order
    aResult = m_aService.setValidity (REPO, ORDER, OffsetDateTime.parse ("2028-01-01T00:00:00Z"), null, AUTHOR);
    assertEquals (EVesStatusOutcome.REFUSED, aResult.getOutcome (), aResult.getMessage ());
    assertEquals (aNewTo, m_aService.readStatus (REPO, ORDER).getValidTo ());

    // Checks of the CLI
    assertEquals (EVesStatusOutcome.REFUSED, m_aService.setValidity (REPO, ORDER, null, null, AUTHOR).getOutcome ());
    assertEquals (EVesStatusOutcome.REFUSED, m_aService.setValidity (REPO, ORDER, aTo, aFrom, AUTHOR).getOutcome ());
    assertEquals (2, m_aService.readStatus (REPO, ORDER).getAllHistory ().size ());
  }

  @Test
  public void testAddStatus () throws Exception
  {
    final VesStatusType aGood = _createStatus ("com.example", "order-rules", "1");
    aGood.setDeprecated (Boolean.TRUE);
    aGood.setDeprecationReason ("old");
    byte [] aContent = _serialize (aGood);

    VesStatusResult aResult = m_aService.addStatus (REPO, aContent.length, () -> _serialize (aGood), null);
    assertEquals (EVesStatusOutcome.CHANGED, aResult.getOutcome (), aResult.getMessage ());
    assertEquals (EVesStatusOperation.ADD_STATUS, aResult.getOperation ());
    assertEquals (ORDER_RULES, aResult.getVESID ());
    assertTrue (Files.exists (_status ("order-rules", "1")));
    assertTrue (Files.exists (_file (m_aRepoDir, "order-rules", "1", ".status.sha256")));
    assertTrue (_readStatus (_status ("order-rules", "1")).isDeprecated ().booleanValue ());
    assertTrue (m_aService.readStatus (REPO, ORDER_RULES).isDeprecated ());

    // The VES has a status now: it is replaced, if the history only grows
    final VesStatusType aOther = _createStatus ("com.example", "order-rules", "1");
    aOther.setDeprecated (Boolean.FALSE);
    final VesStatusHistoryItemType aNewItem = aOther.getHistory ().getHistoryItemAtIndex (0);
    aNewItem.setValue ("Not deprecated");
    final VesStatusHistoryType aGrownHistory = new VesStatusHistoryType ();
    aGrownHistory.addHistoryItem (aGood.getHistory ().getHistoryItemAtIndex (0));
    aGrownHistory.addHistoryItem (aNewItem);
    aOther.setHistory (aGrownHistory);
    aContent = _serialize (aOther);
    final byte [] aOtherContent = aContent;
    aResult = m_aService.addStatus (REPO, aContent.length, () -> aOtherContent, null);
    assertEquals (EVesStatusOutcome.CHANGED, aResult.getOutcome (), aResult.getMessage ());
    assertTrue (aResult.getMessage ().contains ("was replaced"), aResult.getMessage ());
    assertFalse (m_aService.readStatus (REPO, ORDER_RULES).isDeprecated ());
    assertEquals (2, m_aService.readStatus (REPO, ORDER_RULES).getAllHistory ().size ());

    // A status that does not continue the existing history is refused
    final VesStatusType aRewritten = _createStatus ("com.example", "order-rules", "1");
    aRewritten.setDeprecated (Boolean.TRUE);
    final byte [] aRewrittenContent = _serialize (aRewritten);
    aResult = m_aService.addStatus (REPO, aRewrittenContent.length, () -> aRewrittenContent, null);
    assertEquals (EVesStatusOutcome.REFUSED, aResult.getOutcome (), aResult.getMessage ());
    assertTrue (aResult.getMessage ().contains ("history items may only be added"), aResult.getMessage ());
    assertFalse (m_aService.readStatus (REPO, ORDER_RULES).isDeprecated ());
  }

  @Test
  public void testAddStatusRefusals () throws Exception
  {
    final VesStatusType aStatus = _createStatus ("com.example", "order", "1");
    final byte [] aContent = _serialize (aStatus);

    // Hash value
    final String sHash = UploadHelper.getSha256Hex (aContent);
    VesStatusResult aResult = m_aService.addStatus (REPO, aContent.length, () -> aContent, "00" + sHash);
    assertEquals (EVesStatusOutcome.HASH_MISMATCH, aResult.getOutcome ());
    assertFalse (Files.exists (_status ("order", "1")));

    // Size, without reading
    final VesStatusService aSmall = new VesStatusService (m_aRegistry, 10, LOCK_TIMEOUT);
    final boolean [] aRead = { false };
    aResult = aSmall.addStatus (REPO, 11, () -> {
      aRead[0] = true;
      return new byte [11];
    }, null);
    assertEquals (EVesStatusOutcome.TOO_LARGE, aResult.getOutcome ());
    assertFalse (aRead[0]);
    // The announced size is not trusted
    assertEquals (EVesStatusOutcome.TOO_LARGE, aSmall.addStatus (REPO, 1, () -> new byte [11], null).getOutcome ());

    // Not a status
    aResult = m_aService.addStatus (REPO, 6, () -> "no xml".getBytes (StandardCharsets.UTF_8), null);
    assertEquals (EVesStatusOutcome.REFUSED, aResult.getOutcome ());
    assertFalse (aResult.getAllDetails ().isEmpty ());

    // A reason without deprecation is refused by the content check of the status
    final VesStatusType aInconsistent = _createStatus ("com.example", "order", "1");
    aInconsistent.setDeprecationReason ("but not deprecated");
    aResult = m_aService.addStatus (REPO, 1, () -> _serialize (aInconsistent), null);
    assertEquals (EVesStatusOutcome.REFUSED, aResult.getOutcome ());
    assertFalse (aResult.getAllDetails ().isEmpty ());

    // The status of a VES that is not in this repository: nothing is written
    final VesStatusType aOther = _createStatus ("com.example", "order", "99");
    aResult = m_aService.addStatus (REPO, 1, () -> _serialize (aOther), null);
    assertEquals (EVesStatusOutcome.REFUSED, aResult.getOutcome ());
    assertTrue (aResult.getMessage ().contains ("does not exist"), aResult.getMessage ());
    assertFalse (Files.exists (m_aRepoDir.resolve ("com/example/order/99")));

    // A pseudo version in the file
    final VesStatusType aPseudo = _createStatus ("com.example", "order", "latest");
    assertEquals (EVesStatusOutcome.REFUSED,
                  m_aService.addStatus (REPO, 1, () -> _serialize (aPseudo), null).getOutcome ());

    // The replacement must exist
    final VesStatusType aReplacement = _createStatus ("com.example", "order", "1");
    aReplacement.setDeprecated (Boolean.TRUE);
    aReplacement.setReplacement (new com.helger.phive.ves.v10.VesStatusReplacementType ());
    aReplacement.getReplacement ().setGroupId ("com.example");
    aReplacement.getReplacement ().setArtifactId ("nope");
    aReplacement.getReplacement ().setVersion ("1");
    aResult = m_aService.addStatus (REPO, 1, () -> _serialize (aReplacement), null);
    assertEquals (EVesStatusOutcome.REFUSED, aResult.getOutcome ());
    assertFalse (Files.exists (_status ("order", "1")));
  }

  @Test
  public void testReadOnlyAddStatus () throws Exception
  {
    final Path aROCopy = m_aTempDir.resolve ("ro");
    TestRepositories.copyExampleRepository (aROCopy);
    final RepositoryRegistry aRO = _createRegistry ("ro", aROCopy, false);
    try
    {
      final byte [] aContent = _serialize (_createStatus ("com.example", "order", "1"));
      final VesStatusResult aResult = new VesStatusService (aRO, MAX_SIZE, LOCK_TIMEOUT).addStatus ("ro",
                                                                                                    aContent.length,
                                                                                                    () -> aContent,
                                                                                                    null);
      assertEquals (EVesStatusOutcome.NOT_WRITABLE, aResult.getOutcome ());
      assertFalse (Files.exists (_file (aROCopy, "order", "1", ".status")));
    }
    finally
    {
      aRO.onBeforeDestroy (null);
    }
  }

  @Test
  public void testResultsEqualTheCLILogic () throws Exception
  {
    // The CLI commands call the PhiveUploader on the repository with the author of the option; do
    // the same on a second copy of the repository
    final Path aCliDir = m_aTempDir.resolve ("cli");
    TestRepositories.copyExampleRepository (aCliDir);
    final RepositoryRegistry aCliRegistry = _createRegistry ("cli", aCliDir, true);
    try
    {
      final RepositoryEntry aCliEntry = aCliRegistry.getLoadResult ().getEntryOfID ("cli");
      final PhiveUploader aCliUploader = new PhiveUploader (new ScubaUploader (aCliEntry.getStorage ()
                                                                                        .getRepoStorage ())).setAuthor (AUTHOR);
      final DVRCoordinate aVESID = DVRCoordinate.parseOrThrow (ORDER);
      final OffsetDateTime aTo = OffsetDateTime.parse ("2026-12-31T23:59:59Z");
      aCliUploader.setVESDeprecated (aVESID, "reason", DVRCoordinate.parseOrThrow (ORDER_RULES));
      aCliUploader.setVESValidityDate (aVESID, null, aTo);
      aCliUploader.setVESNotDeprecated (aVESID);

      assertEquals (EVesStatusOutcome.CHANGED, _deprecate (ORDER, "reason", ORDER_RULES).getOutcome ());
      assertEquals (EVesStatusOutcome.CHANGED, m_aService.setValidity (REPO, ORDER, null, aTo, AUTHOR).getOutcome ());
      assertEquals (EVesStatusOutcome.CHANGED, m_aService.revertDeprecation (REPO, ORDER, AUTHOR).getOutcome ());

      final VesStatusType aCli = _readStatus (_file (aCliDir, "order", "1", ".status"));
      final VesStatusType aOurs = _readStatus (_status ("order", "1"));
      assertEquals (aCli.isDeprecated (), aOurs.isDeprecated ());
      assertEquals (aCli.getDeprecationReason (), aOurs.getDeprecationReason ());
      assertEquals (aCli.getReplacement (), aOurs.getReplacement ());
      assertEquals (aCli.getValidFrom (), aOurs.getValidFrom ());
      assertEquals (aCli.getValidTo (), aOurs.getValidTo ());
      assertEquals (aCli.getHistory ().getHistoryItemCount (), aOurs.getHistory ().getHistoryItemCount ());
      for (int i = 0; i < aCli.getHistory ().getHistoryItemCount (); i++)
      {
        assertEquals (aCli.getHistory ().getHistoryItemAtIndex (i).getAuthor (),
                      aOurs.getHistory ().getHistoryItemAtIndex (i).getAuthor ());
        assertEquals (aCli.getHistory ().getHistoryItemAtIndex (i).getValue (),
                      aOurs.getHistory ().getHistoryItemAtIndex (i).getValue ());
      }
    }
    finally
    {
      aCliRegistry.onBeforeDestroy (null);
    }
  }

  private void _addVersion (final String sVersion) throws Exception
  {
    // Like "ves add": the coordinate is the one inside of the VES
    final VesType aVES = new VES1Marshaller ().read (_file (m_aRepoDir, "order", "1", ".ves"));
    assertNotNull (aVES);
    aVES.setVersion (sVersion);
    final RepositoryEntry aEntry = m_aRegistry.getLoadResult ().getEntryOfID (REPO);
    assertTrue (new PhiveUploader (new ScubaUploader (aEntry.getStorage ().getRepoStorage ())).addVES (aVES)
                                                                                              .isChanged ());
  }

  @Test
  public void testLatest () throws Exception
  {
    _addVersion ("2");
    _addVersion ("3-SNAPSHOT");

    VesLatestInfo aInfo = m_aService.getLatest (REPO, "com.example", "order", null);
    assertEquals ("com.example:order:3-SNAPSHOT", aInfo.getLatest ());
    assertEquals ("com.example:order:2", aInfo.getLatestRelease ());
    assertEquals ("com.example:order:3-SNAPSHOT", aInfo.getLatestActive ());
    assertEquals ("com.example", aInfo.getGroupID ());
    assertEquals ("order", aInfo.getArtifactID ());

    // Same as the resolver the CLI commands use
    final RepositoryEntry aEntry = m_aRegistry.getLoadResult ().getEntryOfID (REPO);
    final VESLoaderPseudoVersionResolver aResolver = new VESLoaderPseudoVersionResolver (aEntry.getStorage ()
                                                                                                .getRepoStorage ());
    assertEquals (aResolver.getLatestVersion ("com.example", "order", null).getAsSingleID (), aInfo.getLatest ());
    assertEquals (aResolver.getLatestReleaseVersion ("com.example", "order", null).getAsSingleID (),
                  aInfo.getLatestRelease ());

    // Deprecated versions are not active
    assertEquals (EVesStatusOutcome.CHANGED, _deprecate ("com.example:order:3-SNAPSHOT", null, null).getOutcome ());
    aInfo = m_aService.getLatest (REPO, "com.example", "order", null);
    assertEquals ("com.example:order:3-SNAPSHOT", aInfo.getLatest ());
    assertEquals ("com.example:order:2", aInfo.getLatestActive ());
    assertEquals (aResolver.getLatestActiveVersion ("com.example", "order", null, aInfo.getCheckDateTime ())
                           .getAsSingleID (),
                  aInfo.getLatestActive ());

    // Validity at a point in time: version 2 is valid in 2026 only
    assertEquals (EVesStatusOutcome.CHANGED,
                  m_aService.setValidity (REPO,
                                          "com.example:order:2",
                                          OffsetDateTime.parse ("2026-01-01T00:00:00Z"),
                                          OffsetDateTime.parse ("2026-12-31T23:59:59Z"),
                                          AUTHOR).getOutcome ());
    aInfo = m_aService.getLatest (REPO, "com.example", "order", OffsetDateTime.parse ("2026-06-01T00:00:00Z"));
    assertEquals ("com.example:order:2", aInfo.getLatestActive ());
    assertEquals (OffsetDateTime.parse ("2026-06-01T00:00:00Z"), aInfo.getCheckDateTime ());
    aInfo = m_aService.getLatest (REPO, "com.example", "order", OffsetDateTime.parse ("2030-06-01T00:00:00Z"));
    assertEquals ("com.example:order:1", aInfo.getLatestActive ());
    assertEquals (aResolver.getLatestActiveVersion ("com.example",
                                                    "order",
                                                    null,
                                                    OffsetDateTime.parse ("2030-06-01T00:00:00Z"))
                           .getAsSingleID (),
                  aInfo.getLatestActive ());

    // The deprecation can be reverted
    assertEquals (EVesStatusOutcome.CHANGED,
                  m_aService.revertDeprecation (REPO, "com.example:order:3-SNAPSHOT", AUTHOR).getOutcome ());
    assertEquals ("com.example:order:3-SNAPSHOT",
                  m_aService.getLatest (REPO, "com.example", "order", null).getLatestActive ());

    // Unknown artifact
    aInfo = m_aService.getLatest (REPO, "com.example", "nope", null);
    assertNull (aInfo.getLatest ());
    assertNull (aInfo.getLatestRelease ());
    assertNull (aInfo.getLatestActive ());

    assertThrows (IllegalArgumentException.class, () -> m_aService.getLatest (REPO, "", "order", null));
    assertThrows (IllegalArgumentException.class, () -> m_aService.getLatest (REPO, "com.example", null, null));
    assertThrows (RepositoryAccessException.class, () -> m_aService.getLatest ("nope", "com.example", "order", null));
  }

  @Test
  public void testBusyRepository () throws Exception
  {
    final CountDownLatch aHolding = new CountDownLatch (1);
    final CountDownLatch aRelease = new CountDownLatch (1);
    final ExecutorService aExec = Executors.newSingleThreadExecutor ();
    try
    {
      // The upload holds the write lock of the repository
      final Future <?> aHolder = aExec.submit ( () -> {
        m_aRegistry.withWriteAccess (REPO, LOCK_TIMEOUT, aEntry -> {
          aHolding.countDown ();
          try
          {
            aRelease.await (10, TimeUnit.SECONDS);
          }
          catch (final InterruptedException ex)
          {
            Thread.currentThread ().interrupt ();
          }
          return null;
        });
        return null;
      });
      assertTrue (aHolding.await (5, TimeUnit.SECONDS));

      final VesStatusService aImpatient = new VesStatusService (m_aRegistry, MAX_SIZE, 100);
      final VesStatusResult aResult = aImpatient.deprecate (REPO, ORDER, null, null, AUTHOR);
      assertEquals (EVesStatusOutcome.BUSY, aResult.getOutcome ());
      assertFalse (Files.exists (_status ("order", "1")));
      // Reading does not need the write lock
      assertTrue (aImpatient.readStatus (REPO, ORDER).isVESExisting ());

      aRelease.countDown ();
      aHolder.get (5, TimeUnit.SECONDS);
    }
    finally
    {
      aRelease.countDown ();
      aExec.shutdownNow ();
    }
    assertEquals (EVesStatusOutcome.CHANGED, _deprecate (ORDER, null, null).getOutcome ());
  }

  @Test
  public void testConcurrentChangesAreSerialised () throws Exception
  {
    // Read-modify-write of one status file by several threads, mixed with uploads of the upload
    // service: no change of the history is lost
    final int nThreads = 8;
    final byte [] aXSD = Files.readAllBytes (_file (m_aRepoDir, "order-xsd", "1", ".xsd"));
    final UploadService aUploadService = new UploadService (m_aRegistry, MAX_SIZE, LOCK_TIMEOUT);
    final ExecutorService aExec = Executors.newFixedThreadPool (nThreads);
    try
    {
      final CountDownLatch aStart = new CountDownLatch (1);
      final List <Future <EVesStatusOutcome>> aFutures = new ArrayList <> ();
      final List <Future <EUploadOutcome>> aUploads = new ArrayList <> ();
      for (int i = 0; i < nThreads; i++)
      {
        final OffsetDateTime aFrom = OffsetDateTime.parse ("2026-01-01T00:00:00Z").plusDays (i);
        aFutures.add (aExec.submit ( () -> {
          aStart.await ();
          return m_aService.setValidity (REPO, ORDER, aFrom, null, AUTHOR).getOutcome ();
        }));
        final String sCoordinate = "com.example:order-xsd:50." + i;
        aUploads.add (aExec.submit ( () -> {
          aStart.await ();
          return aUploadService.upload (new UploadRequest (REPO, sCoordinate, "x.xsd", aXSD.length, () -> aXSD, null, false))
                               .getOutcome ();
        }));
      }
      aStart.countDown ();
      for (final Future <EVesStatusOutcome> aFuture : aFutures)
        assertEquals (EVesStatusOutcome.CHANGED, aFuture.get (30, TimeUnit.SECONDS));
      for (final Future <EUploadOutcome> aFuture : aUploads)
        assertEquals (EUploadOutcome.UPLOADED, aFuture.get (30, TimeUnit.SECONDS));
    }
    finally
    {
      aExec.shutdownNow ();
    }
    assertEquals (nThreads, _readStatus (_status ("order", "1")).getHistory ().getHistoryItemCount ());
    assertEquals (nThreads, m_aService.readStatus (REPO, ORDER).getAllHistory ().size ());
  }

  @Test
  public void testAudit () throws Exception
  {
    assertEquals (EVesStatusOutcome.CHANGED, _deprecate (ORDER, "this free text is not audited", null).getOutcome ());
    assertEquals (EVesStatusOutcome.UNCHANGED, _deprecate (ORDER, null, null).getOutcome ());
    assertEquals (EVesStatusOutcome.REFUSED, _deprecate ("com.example:order:99", null, null).getOutcome ());
    assertEquals (EVesStatusOutcome.REFUSED, _deprecate ("nonsense", null, null).getOutcome ());
    assertEquals (EVesStatusOutcome.REFUSED,
                  m_aService.setValidity (REPO, ORDER, null, null, AUTHOR).getOutcome ());
    final byte [] aBad = "no xml".getBytes (StandardCharsets.UTF_8);
    assertEquals (EVesStatusOutcome.REFUSED, m_aService.addStatus (REPO, aBad.length, () -> aBad, null).getOutcome ());
    // Not audited: reading
    m_aService.readStatus (REPO, ORDER);
    m_aService.getLatest (REPO, "com.example", "order", null);

    synchronized (m_aAuditItems)
    {
      assertEquals (6, m_aAuditItems.size (), m_aAuditItems.toString ());
      final IAuditItem aOK = m_aAuditItems.get (0);
      assertTrue (aOK.isSuccess ());
      assertEquals ("test-user", aOK.getUserID ());
      for (final String sPart : new String [] { VesStatusService.AUDIT_ACTION, REPO, ORDER, "deprecate", "CHANGED" })
        assertTrue (aOK.getAction ().contains (sPart), sPart + " in " + aOK.getAction ());
      // No free text of the user
      assertFalse (aOK.getAction ().contains ("free text"));

      assertTrue (m_aAuditItems.get (1).isSuccess ());
      assertTrue (m_aAuditItems.get (1).getAction ().contains ("UNCHANGED"));
      for (int i = 2; i < 6; i++)
      {
        assertFalse (m_aAuditItems.get (i).isSuccess (), m_aAuditItems.get (i).toString ());
        assertTrue (m_aAuditItems.get (i).getAction ().contains ("REFUSED"));
      }
      assertTrue (m_aAuditItems.get (5).getAction ().contains ("add-status"));
    }
  }
}
