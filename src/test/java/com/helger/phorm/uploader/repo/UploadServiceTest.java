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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.helger.config.ConfigFactory;
import com.helger.diver.api.coord.DVRCoordinate;
import com.helger.io.resource.FileSystemResource;
import com.helger.phorm.uploader.config.AppSettings;
import com.helger.photon.audit.AbstractAuditor;
import com.helger.photon.audit.AuditHelper;
import com.helger.photon.audit.IAuditItem;
import com.helger.photon.audit.IAuditor;
import com.helger.scuba.api.ScubaUploaderSettings;
import com.helger.scuba.upload.ScubaUploader;

/**
 * Test class for class {@link UploadService} on a temporary copy of the example repository.
 *
 * @author Philip Helger
 */
public final class UploadServiceTest
{
  private static final String REPO = "rw";
  private static final long MAX_SIZE = 1_000_000;
  private static final long LOCK_TIMEOUT = 5_000;

  @TempDir
  private Path m_aTempDir;

  private Path m_aRepoDir;
  private RepositoryRegistry m_aRegistry;
  private UploadService m_aService;
  private byte [] m_aXSD;
  private IAuditor m_aOldAuditor;
  private final List <IAuditItem> m_aAuditItems = new ArrayList <> ();

  @BeforeEach
  public void setUp () throws IOException
  {
    m_aRepoDir = m_aTempDir.resolve ("repo");
    TestRepositories.copyExampleRepository (m_aRepoDir);
    m_aRegistry = _createRegistry (REPO, m_aRepoDir, true);
    m_aService = new UploadService (m_aRegistry, MAX_SIZE, LOCK_TIMEOUT);
    m_aXSD = Files.readAllBytes (m_aRepoDir.resolve ("com/example/order-xsd/1/order-xsd-1.xsd"));

    // Record the audit
    m_aOldAuditor = AuditHelper.getAuditor ();
    AuditHelper.setAuditor (new AbstractAuditor (() -> "test-user")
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

  private RepositoryRegistry _createRegistry (final String sID,
                                              final Path aDir,
                                              final boolean bWritable) throws IOException
  {
    final Path aConfig = m_aTempDir.resolve ("repositories-" + sID + ".xml");
    TestRepositories.writeConfig (aConfig, sID, aDir, bWritable);
    return new RepositoryRegistry (RepositoryLoader.load (aConfig.toString (), ConfigFactory.getDefaultConfig ()),
                                   () -> RepositoryLoader.load (aConfig.toString (),
                                                                ConfigFactory.getDefaultConfig ()));
  }

  private static UploadRequest _request (final String sCoordinate,
                                         final String sFileName,
                                         final byte [] aContent,
                                         final String sExpectedSha256,
                                         final boolean bDryRun)
  {
    return new UploadRequest (REPO, sCoordinate, sFileName, aContent.length, () -> aContent, sExpectedSha256, bDryRun);
  }

  private UploadResult _upload (final String sCoordinate, final byte [] aContent)
  {
    return m_aService.upload (_request (sCoordinate, "some.xsd", aContent, null, false));
  }

  private byte [] _modifiedXSD (final String sMarker)
  {
    return new String (m_aXSD, StandardCharsets.UTF_8).replace ("</xs:schema>", "<!-- " + sMarker + " --></xs:schema>")
                                                      .getBytes (StandardCharsets.UTF_8);
  }

  private Path _file (final String sArtifact, final String sVersion, final String sExt)
  {
    return m_aRepoDir.resolve ("com/example/" + sArtifact + "/" + sVersion + "/" + sArtifact + "-" + sVersion + sExt);
  }

  @Test
  public void testScubaSettingsUseTheConfiguredZipLimitsPerUploader ()
  {
    final ScubaUploaderSettings aSettings = UploadService.createScubaSettings (true);
    assertTrue (aSettings.isAllowOverwriteExisting ());
    assertFalse (UploadService.createScubaSettings (false).isAllowOverwriteExisting ());
    // The limits belong to these settings, not to the process
    assertNotNull (aSettings.getZipWalkerSettings ());
    assertEquals (AppSettings.getUploadZipMaxEntryCount (), aSettings.getZipWalkerSettings ().getMaxEntryCount ());
    assertEquals (AppSettings.getUploadZipMaxUnzippedSize (),
                  aSettings.getZipWalkerSettings ().getMaxTotalUncompressedBytes ());
    // The macOS folder is skipped
    assertTrue (aSettings.isSkipZipMacOsFolder ());
  }

  @Test
  public void testUploadIntoEmptyRepositoryCreatesTheTopToc () throws Exception
  {
    // A new repository is an empty directory (the uploader never creates the base directory)
    final Path aEmptyDir = Files.createDirectories (m_aTempDir.resolve ("empty-repo"));
    final RepositoryRegistry aRegistry = _createRegistry ("empty", aEmptyDir, true);
    try
    {
      final UploadService aService = new UploadService (aRegistry, MAX_SIZE, LOCK_TIMEOUT);
      final UploadResult aResult = aService.upload (new UploadRequest ("empty",
                                                                       "com.example:first-xsd:1",
                                                                       "first.xsd",
                                                                       m_aXSD.length,
                                                                       () -> m_aXSD,
                                                                       null,
                                                                       false));
      assertEquals (EUploadOutcome.UPLOADED, aResult.getOutcome (), aResult.getMessage ());
      assertTrue (Files.isRegularFile (aEmptyDir.resolve ("toptoc-diver.xml")));
      assertTrue (Files.isRegularFile (aEmptyDir.resolve ("com/example/first-xsd/toc-diver.xml")));
    }
    finally
    {
      aRegistry.onBeforeDestroy (null);
    }
  }

  @Test
  public void testUploadLowerCasesTheFileExtension () throws IOException
  {
    final UploadResult aResult = m_aService.upload (_request ("com.example:order-xsd:3",
                                                              "My.XSD",
                                                              m_aXSD,
                                                              null,
                                                              false));
    assertEquals (EUploadOutcome.UPLOADED, aResult.getOutcome (), aResult.getMessage ());
    assertEquals (".xsd", aResult.getFileExt ());
    assertArrayEquals (m_aXSD, Files.readAllBytes (_file ("order-xsd", "3", ".xsd")));
  }

  @Test
  public void testUploadNewRelease () throws IOException
  {
    final UploadResult aResult = _upload ("com.example:order-xsd:2", m_aXSD);
    assertEquals (EUploadOutcome.UPLOADED, aResult.getOutcome (), aResult.getMessage ());
    assertTrue (aResult.isSuccess ());
    assertFalse (aResult.isOverwrite ());
    assertEquals ("com.example:order-xsd:2", aResult.getCoordinate ());
    assertEquals (".xsd", aResult.getFileExt ());
    assertEquals (UploadHelper.getSha256Hex (m_aXSD), aResult.getSha256 ());
    assertEquals (m_aXSD.length, aResult.getSize ());

    assertArrayEquals (m_aXSD, Files.readAllBytes (_file ("order-xsd", "2", ".xsd")));
    assertTrue (Files.exists (_file ("order-xsd", "2", ".xsd.sha256")));
    final List <String> aVersions = RepositoryBrowser.getVersions (m_aRegistry.getLoadResult ().getEntryOfID (REPO),
                                                                   "com.example",
                                                                   "order-xsd")
                                                     .stream ()
                                                     .map (RepositoryVersionInfo::getVersion)
                                                     .toList ();
    assertEquals (List.of ("1", "2"), aVersions);
  }

  @Test
  public void testExistingReleaseIsNeverOverwritten () throws IOException
  {
    final byte [] aOriginal = Files.readAllBytes (_file ("order-xsd", "1", ".xsd"));
    final UploadResult aResult = _upload ("com.example:order-xsd:1", _modifiedXSD ("changed"));
    assertEquals (EUploadOutcome.REFUSED_WORM, aResult.getOutcome ());
    assertFalse (aResult.isSuccess ());
    assertArrayEquals (aOriginal, Files.readAllBytes (_file ("order-xsd", "1", ".xsd")));

    // Also with identical content: the CLI has no special case for that
    assertEquals (EUploadOutcome.REFUSED_WORM, _upload ("com.example:order-xsd:1", m_aXSD).getOutcome ());

    // Same for a new release that was uploaded before
    assertEquals (EUploadOutcome.UPLOADED, _upload ("com.example:order-xsd:3", m_aXSD).getOutcome ());
    assertEquals (EUploadOutcome.REFUSED_WORM,
                  _upload ("com.example:order-xsd:3", _modifiedXSD ("again")).getOutcome ());
    assertArrayEquals (m_aXSD, Files.readAllBytes (_file ("order-xsd", "3", ".xsd")));
  }

  @Test
  public void testSnapshotMayBeOverwritten () throws IOException
  {
    final byte [] aV1 = _modifiedXSD ("first");
    final byte [] aV2 = _modifiedXSD ("second");
    UploadResult aResult = _upload ("com.example:order-xsd:1.1-SNAPSHOT", aV1);
    assertEquals (EUploadOutcome.UPLOADED, aResult.getOutcome (), aResult.getMessage ());
    assertFalse (aResult.isOverwrite ());
    assertArrayEquals (aV1, Files.readAllBytes (_file ("order-xsd", "1.1-SNAPSHOT", ".xsd")));

    aResult = _upload ("com.example:order-xsd:1.1-SNAPSHOT", aV2);
    assertEquals (EUploadOutcome.UPLOADED, aResult.getOutcome (), aResult.getMessage ());
    assertTrue (aResult.isOverwrite ());
    assertArrayEquals (aV2, Files.readAllBytes (_file ("order-xsd", "1.1-SNAPSHOT", ".xsd")));
    assertEquals (UploadHelper.getSha256Hex (aV2),
                  new String (Files.readAllBytes (_file ("order-xsd", "1.1-SNAPSHOT", ".xsd.sha256")),
                              StandardCharsets.UTF_8).trim ().split ("\\s+")[0]);

    // Lower case qualifier
    assertEquals (EUploadOutcome.UPLOADED, _upload ("com.example:order-xsd:1.2.0-snapshot", aV1).getOutcome ());
    final UploadResult aAgain = _upload ("com.example:order-xsd:1.2.0-snapshot", aV2);
    assertEquals (EUploadOutcome.UPLOADED, aAgain.getOutcome ());
    assertTrue (aAgain.isOverwrite ());
  }

  @Test
  public void testClassifierIsNotSnapshot ()
  {
    assertEquals (EUploadOutcome.UPLOADED, _upload ("com.example:order-xsd:5:SNAPSHOT", m_aXSD).getOutcome ());
    assertEquals (EUploadOutcome.REFUSED_WORM,
                  _upload ("com.example:order-xsd:5:SNAPSHOT", _modifiedXSD ("x")).getOutcome ());
  }

  @Test
  public void testDryRunWritesNothing () throws IOException
  {
    final byte [] aTocBefore = Files.readAllBytes (m_aRepoDir.resolve ("com/example/order-xsd/toc-diver.xml"));
    final byte [] aTopTocBefore = Files.readAllBytes (m_aRepoDir.resolve ("toptoc-diver.xml"));

    UploadResult aResult = m_aService.upload (_request ("com.example:order-xsd:7", "x.xsd", m_aXSD, null, true));
    assertEquals (EUploadOutcome.WOULD_UPLOAD, aResult.getOutcome (), aResult.getMessage ());
    assertTrue (aResult.isSuccess ());
    assertFalse (aResult.isOverwrite ());
    assertEquals (UploadHelper.getSha256Hex (m_aXSD), aResult.getSha256 ());
    assertFalse (Files.exists (_file ("order-xsd", "7", ".xsd")));
    assertFalse (Files.exists (_file ("order-xsd", "7", ".xsd.sha256")));
    assertArrayEquals (aTocBefore, Files.readAllBytes (m_aRepoDir.resolve ("com/example/order-xsd/toc-diver.xml")));
    assertArrayEquals (aTopTocBefore, Files.readAllBytes (m_aRepoDir.resolve ("toptoc-diver.xml")));

    // The same checks as the upload: existing release
    aResult = m_aService.upload (_request ("com.example:order-xsd:1", "x.xsd", m_aXSD, null, true));
    assertEquals (EUploadOutcome.REFUSED_WORM, aResult.getOutcome ());
    // Invalid content
    aResult = m_aService.upload (_request ("com.example:order-xsd:7",
                                           "x.xsd",
                                           "no xml".getBytes (StandardCharsets.UTF_8),
                                           null,
                                           true));
    assertEquals (EUploadOutcome.INVALID, aResult.getOutcome ());
    // Existing SNAPSHOT: would overwrite
    assertEquals (EUploadOutcome.UPLOADED, _upload ("com.example:order-xsd:7-SNAPSHOT", m_aXSD).getOutcome ());
    aResult = m_aService.upload (_request ("com.example:order-xsd:7-SNAPSHOT",
                                           "x.xsd",
                                           _modifiedXSD ("n"),
                                           null,
                                           true));
    assertEquals (EUploadOutcome.WOULD_UPLOAD, aResult.getOutcome ());
    assertTrue (aResult.isOverwrite ());
    assertArrayEquals (m_aXSD, Files.readAllBytes (_file ("order-xsd", "7-SNAPSHOT", ".xsd")));
  }

  @Test
  public void testExpectedHash ()
  {
    final String sHash = UploadHelper.getSha256Hex (m_aXSD);
    UploadResult aResult = m_aService.upload (_request ("com.example:order-xsd:8",
                                                        "x.xsd",
                                                        m_aXSD,
                                                        "00" + sHash,
                                                        false));
    assertEquals (EUploadOutcome.HASH_MISMATCH, aResult.getOutcome ());
    assertFalse (Files.exists (_file ("order-xsd", "8", ".xsd")));

    // Upper case and surrounding blanks are accepted, as in the CLI
    aResult = m_aService.upload (_request ("com.example:order-xsd:8",
                                           "x.xsd",
                                           m_aXSD,
                                           " " + sHash.toUpperCase () + " ",
                                           false));
    assertEquals (EUploadOutcome.UPLOADED, aResult.getOutcome (), aResult.getMessage ());
  }

  @Test
  public void testTooLargeIsRejectedWithoutReading ()
  {
    final UploadService aSmall = new UploadService (m_aRegistry, 10, LOCK_TIMEOUT);
    final AtomicBoolean aRead = new AtomicBoolean (false);
    final UploadResult aResult = aSmall.upload (new UploadRequest (REPO, "com.example:order-xsd:9", "x.xsd", 11, () -> {
      aRead.set (true);
      return new byte [11];
    }, null, false));
    assertEquals (EUploadOutcome.TOO_LARGE, aResult.getOutcome ());
    assertFalse (aRead.get ());

    // The announced size is not trusted
    final UploadResult aLying = aSmall.upload (new UploadRequest (REPO,
                                                                  "com.example:order-xsd:9",
                                                                  "x.xsd",
                                                                  1,
                                                                  () -> new byte [11],
                                                                  null,
                                                                  false));
    assertEquals (EUploadOutcome.TOO_LARGE, aLying.getOutcome ());
    assertFalse (Files.exists (_file ("order-xsd", "9", ".xsd")));
  }

  @Test
  public void testInvalidInput ()
  {
    // Not XML
    UploadResult aResult = m_aService.upload (_request ("com.example:order-xsd:10",
                                                        "x.xsd",
                                                        "not xml".getBytes (StandardCharsets.UTF_8),
                                                        null,
                                                        false));
    assertEquals (EUploadOutcome.INVALID, aResult.getOutcome ());
    assertFalse (aResult.getAllDetails ().isEmpty ());
    assertFalse (Files.exists (_file ("order-xsd", "10", ".xsd")));

    // No check for the extension
    aResult = m_aService.upload (_request ("com.example:order-xsd:10", "x.txt", m_aXSD, null, false));
    assertEquals (EUploadOutcome.INVALID, aResult.getOutcome ());
    // No extension
    aResult = m_aService.upload (_request ("com.example:order-xsd:10", "xsd", m_aXSD, null, false));
    assertEquals (EUploadOutcome.INVALID, aResult.getOutcome ());
    // Bad coordinates
    for (final String sCoord : new String [] { null,
                                               "",
                                               "a:b",
                                               "a:b:c:d:e",
                                               "com.example:order-xsd:latest",
                                               "com.example:order-xsd:1/../x" })
    {
      aResult = m_aService.upload (_request (sCoord, "x.xsd", m_aXSD, null, false));
      assertEquals (EUploadOutcome.INVALID, aResult.getOutcome (), String.valueOf (sCoord));
      assertNull (aResult.getCoordinate (), String.valueOf (sCoord));
    }
    // No repository
    aResult = m_aService.upload (new UploadRequest (null,
                                                    "com.example:order-xsd:10",
                                                    "x.xsd",
                                                    1,
                                                    () -> m_aXSD,
                                                    null,
                                                    false));
    assertEquals (EUploadOutcome.INVALID, aResult.getOutcome ());
  }

  @Test
  public void testVESAndStatusAreNotUploadedAsFiles () throws IOException
  {
    // The checks for these extensions exist since the VES library is used, but "ves add FILE" is
    // not
    // offered and a status is changed on its own page
    final byte [] aVES = Files.readAllBytes (m_aRepoDir.resolve ("com/example/order/1/order-1.ves"));
    for (final String sFileName : new String [] { "x.ves", "x.VES", "x.status" })
    {
      for (final boolean bDryRun : new boolean [] { false, true })
      {
        final UploadResult aResult = m_aService.upload (_request ("com.example:order:2",
                                                                  sFileName,
                                                                  aVES,
                                                                  null,
                                                                  bDryRun));
        assertEquals (EUploadOutcome.INVALID, aResult.getOutcome (), sFileName);
        assertTrue (aResult.getMessage ().contains ("VES status"), aResult.getMessage ());
      }
    }
    assertFalse (Files.exists (m_aRepoDir.resolve ("com/example/order/2")));
    // Also not for a SNAPSHOT version
    assertEquals (EUploadOutcome.INVALID,
                  m_aService.upload (_request ("com.example:order:2-SNAPSHOT", "x.status", aVES, null, false))
                            .getOutcome ());
    assertFalse (Files.exists (m_aRepoDir.resolve ("com/example/order/2-SNAPSHOT")));
  }

  @Test
  public void testExtensionIsLowerCased ()
  {
    final UploadResult aResult = m_aService.upload (_request ("com.example:order-xsd:11",
                                                              "My File.XSD",
                                                              m_aXSD,
                                                              null,
                                                              false));
    assertEquals (EUploadOutcome.UPLOADED, aResult.getOutcome (), aResult.getMessage ());
    assertEquals (".xsd", aResult.getFileExt ());
    assertTrue (Files.exists (_file ("order-xsd", "11", ".xsd")));
  }

  @Test
  public void testNotWritableAndUnknownRepository () throws Exception
  {
    final Path aROCopy = m_aTempDir.resolve ("ro");
    TestRepositories.copyExampleRepository (aROCopy);
    final RepositoryRegistry aRO = _createRegistry ("ro", aROCopy, false);
    try
    {
      final UploadService aService = new UploadService (aRO, MAX_SIZE, LOCK_TIMEOUT);
      UploadResult aResult = aService.upload (new UploadRequest ("ro",
                                                                 "com.example:order-xsd:2",
                                                                 "x.xsd",
                                                                 m_aXSD.length,
                                                                 () -> m_aXSD,
                                                                 null,
                                                                 false));
      assertEquals (EUploadOutcome.NOT_WRITABLE, aResult.getOutcome ());
      assertFalse (Files.exists (aROCopy.resolve ("com/example/order-xsd/2/order-xsd-2.xsd")));
      // The check only is refused as well
      aResult = aService.upload (new UploadRequest ("ro",
                                                    "com.example:order-xsd:2",
                                                    "x.xsd",
                                                    m_aXSD.length,
                                                    () -> m_aXSD,
                                                    null,
                                                    true));
      assertEquals (EUploadOutcome.NOT_WRITABLE, aResult.getOutcome ());
    }
    finally
    {
      aRO.onBeforeDestroy (null);
    }

    final UploadResult aUnknown = m_aService.upload (new UploadRequest ("nope",
                                                                        "com.example:order-xsd:2",
                                                                        "x.xsd",
                                                                        m_aXSD.length,
                                                                        () -> m_aXSD,
                                                                        null,
                                                                        false));
    assertEquals (EUploadOutcome.NOT_WRITABLE, aUnknown.getOutcome ());
  }

  @Test
  public void testBusyRepository () throws Exception
  {
    final CountDownLatch aHolding = new CountDownLatch (1);
    final CountDownLatch aRelease = new CountDownLatch (1);
    final ExecutorService aExec = Executors.newSingleThreadExecutor ();
    try
    {
      final Future <?> aHolder = aExec.submit (() -> {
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

      final UploadService aImpatient = new UploadService (m_aRegistry, MAX_SIZE, 100);
      final UploadResult aResult = aImpatient.upload (_request ("com.example:order-xsd:12",
                                                                "x.xsd",
                                                                m_aXSD,
                                                                null,
                                                                false));
      assertEquals (EUploadOutcome.BUSY, aResult.getOutcome ());
      assertFalse (Files.exists (_file ("order-xsd", "12", ".xsd")));
      // A check only does not need the write lock
      assertEquals (EUploadOutcome.WOULD_UPLOAD,
                    aImpatient.upload (_request ("com.example:order-xsd:12", "x.xsd", m_aXSD, null, true))
                              .getOutcome ());

      aRelease.countDown ();
      aHolder.get (5, TimeUnit.SECONDS);
    }
    finally
    {
      aRelease.countDown ();
      aExec.shutdownNow ();
    }
    assertEquals (EUploadOutcome.UPLOADED, _upload ("com.example:order-xsd:12", m_aXSD).getOutcome ());
  }

  @Test
  public void testConcurrentUploadsAreSerialised () throws Exception
  {
    final int nThreads = 8;
    final ExecutorService aExec = Executors.newFixedThreadPool (nThreads);
    try
    {
      final CountDownLatch aStart = new CountDownLatch (1);
      final List <Future <UploadResult>> aFutures = new ArrayList <> ();
      for (int i = 0; i < nThreads; i++)
      {
        final String sCoord = "com.example:order-xsd:20." + i;
        final byte [] aContent = _modifiedXSD ("thread " + i);
        aFutures.add (aExec.submit (() -> {
          aStart.await ();
          return _upload (sCoord, aContent);
        }));
      }
      aStart.countDown ();
      for (final Future <UploadResult> aFuture : aFutures)
      {
        final UploadResult aResult = aFuture.get (30, TimeUnit.SECONDS);
        assertEquals (EUploadOutcome.UPLOADED, aResult.getOutcome (), aResult.getMessage ());
      }
    }
    finally
    {
      aExec.shutdownNow ();
    }

    // No update of the table of contents was lost
    final List <String> aVersions = RepositoryBrowser.getVersions (m_aRegistry.getLoadResult ().getEntryOfID (REPO),
                                                                   "com.example",
                                                                   "order-xsd")
                                                     .stream ()
                                                     .map (RepositoryVersionInfo::getVersion)
                                                     .toList ();
    assertEquals (1 + nThreads, aVersions.size (), aVersions.toString ());
  }

  @Test
  public void testAudit ()
  {
    final byte [] aFile = _modifiedXSD ("audit");
    assertEquals (EUploadOutcome.UPLOADED, _upload ("com.example:order-xsd:30", aFile).getOutcome ());
    assertEquals (EUploadOutcome.REFUSED_WORM, _upload ("com.example:order-xsd:30", aFile).getOutcome ());
    assertEquals (EUploadOutcome.TOO_LARGE,
                  new UploadService (m_aRegistry, 5, LOCK_TIMEOUT).upload (_request ("com.example:order-xsd:31",
                                                                                     "x.xsd",
                                                                                     aFile,
                                                                                     null,
                                                                                     false)).getOutcome ());
    // Not audited: a check only
    assertEquals (EUploadOutcome.WOULD_UPLOAD,
                  m_aService.upload (_request ("com.example:order-xsd:32", "x.xsd", aFile, null, true)).getOutcome ());

    synchronized (m_aAuditItems)
    {
      assertEquals (3, m_aAuditItems.size (), m_aAuditItems.toString ());
      final IAuditItem aOK = m_aAuditItems.get (0);
      assertTrue (aOK.isSuccess ());
      assertEquals ("test-user", aOK.getUserID ());
      for (final String sPart : new String [] { UploadService.AUDIT_ACTION,
                                                REPO,
                                                "com.example:order-xsd:30",
                                                ".xsd",
                                                UploadHelper.getSha256Hex (aFile),
                                                "UPLOADED" })
        assertTrue (aOK.getAction ().contains (sPart), sPart + " in " + aOK.getAction ());
      // No file content
      assertFalse (aOK.getAction ().contains ("audit -->"));

      final IAuditItem aRefused = m_aAuditItems.get (1);
      assertFalse (aRefused.isSuccess ());
      assertTrue (aRefused.getAction ().contains ("REFUSED_WORM"));
      final IAuditItem aTooLarge = m_aAuditItems.get (2);
      assertFalse (aTooLarge.isSuccess ());
      assertTrue (aTooLarge.getAction ().contains ("TOO_LARGE"));
    }
  }

  @Test
  public void testWrittenFilesEqualTheCLILogic () throws Exception
  {
    // The CLI command "upload" calls ScubaUploader.addResource with a file and the settings
    // derived from its options; do the same on a second copy of the repository
    final Path aCliDir = m_aTempDir.resolve ("cli");
    TestRepositories.copyExampleRepository (aCliDir);
    final RepositoryRegistry aCliRegistry = _createRegistry ("cli", aCliDir, true);
    try
    {
      final File aFile = m_aTempDir.resolve ("order-xsd.xsd").toFile ();
      Files.write (aFile.toPath (), m_aXSD);
      final RepositoryEntry aCliEntry = aCliRegistry.getLoadResult ().getEntryOfID ("cli");
      new ScubaUploader (aCliEntry.getStorage ().getRepoStorage (),
                         new ScubaUploaderSettings ().setAllowOverwriteExisting (false)).addResource (DVRCoordinate.parseOrThrow ("com.example:order-xsd:40"),
                                                                                                      new FileSystemResource (aFile));

      assertEquals (EUploadOutcome.UPLOADED, _upload ("com.example:order-xsd:40", m_aXSD).getOutcome ());

      for (final String sExt : new String [] { ".xsd", ".xsd.sha256" })
      {
        final byte [] aCli = Files.readAllBytes (aCliDir.resolve ("com/example/order-xsd/40/order-xsd-40" + sExt));
        assertNotNull (aCli);
        assertArrayEquals (aCli, Files.readAllBytes (_file ("order-xsd", "40", sExt)), sExt);
      }
    }
    finally
    {
      aCliRegistry.onBeforeDestroy (null);
    }
  }
}
