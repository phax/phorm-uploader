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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.helger.base.string.StringHex;
import com.helger.config.ConfigFactory;
import com.helger.diver.api.coord.DVRCoordinate;
import com.helger.diver.api.version.DVRVersion;
import com.helger.diver.repo.toc.RepoToc;
import com.helger.scuba.upload.ScubaUploader;
import com.helger.security.messagedigest.EMessageDigestAlgorithm;

/**
 * Test class for class {@link RepositoryBrowser}. The results are compared with what the ph-scuba
 * commands <code>versions</code> and <code>exists</code> do on the same repository: the CLI calls
 * <code>readTocModel</code> and <code>getAllVersionsOnly</code> and
 * <code>IRepoStorageWithToc.exists</code>, and the ph-scuba class {@link ScubaUploader} is used
 * here for the existence check.
 *
 * @author Philip Helger
 */
public final class RepositoryBrowserTest
{
  @TempDir
  private Path m_aTempDir;

  private RepositoryLoadResult m_aResult;
  private RepositoryEntry m_aEntry;

  @BeforeEach
  public void loadExample () throws URISyntaxException
  {
    final File aConfigFile = new File (getClass ().getResource ("/example-repository/repositories.xml").toURI ());
    m_aResult = RepositoryLoader.load (aConfigFile.getPath (), ConfigFactory.getDefaultConfig ());
    m_aEntry = m_aResult.getEntryOfID ("example-rules");
    assertNotNull (m_aEntry);
    assertTrue (m_aEntry.isOpen ());
  }

  @AfterEach
  public void closeAll ()
  {
    m_aResult.close ();
  }

  private void _copyExample (final Path aRepoDir) throws IOException
  {
    final Path aSource = new File (getClass ().getResource ("/example-repository/example-rules").getPath ()).toPath ();
    try (Stream <Path> aStream = Files.walk (aSource))
    {
      for (final Path aPath : aStream.toList ())
      {
        final Path aTarget = aRepoDir.resolve (aSource.relativize (aPath).toString ());
        if (Files.isDirectory (aPath))
          Files.createDirectories (aTarget);
        else
          Files.copy (aPath, aTarget);
      }
    }
  }

  private RepositoryLoadResult _load (final String sID, final boolean bWritable, final String sBaseDir)
                                                                                                        throws IOException
  {
    final Path aConfig = m_aTempDir.resolve ("repositories-" + sID + ".xml");
    Files.writeString (aConfig,
                       "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                                "<repositories xmlns=\"urn:fdc:com:helger:diver:repoconfig:v1.0\">\n" +
                                "  <repository id=\"" +
                                sID +
                                "\" type=\"localfs\" toptoc=\"diver-xml\"" +
                                (bWritable ? " writable=\"true\"" : "") +
                                ">\n" +
                                "    <property name=\"basedir\">" +
                                sBaseDir +
                                "</property>\n" +
                                "  </repository>\n" +
                                "</repositories>\n",
                       StandardCharsets.UTF_8);
    return RepositoryLoader.load (aConfig.toString (), ConfigFactory.getDefaultConfig ());
  }

  /** The logic of <code>scuba versions</code> */
  private static List <String> _scubaVersions (final RepositoryEntry aEntry,
                                               final String sGroup,
                                               final String sArtifact)
  {
    final RepoToc aToc = aEntry.getStorage ().getRepoStorage ().readTocModel (sGroup, sArtifact);
    final List <String> ret = new ArrayList <> ();
    if (aToc != null)
      for (final DVRVersion aVersion : aToc.getAllVersionsOnly ())
        ret.add (new DVRCoordinate (sGroup, sArtifact, aVersion).getAsSingleID ());
    return ret;
  }

  @Test
  public void testTopTocEnumeration ()
  {
    assertTrue (RepositoryBrowser.canEnumerate (m_aEntry));
    assertEquals (List.of ("com"), RepositoryBrowser.getTopLevelGroups (m_aEntry));
    assertEquals (List.of ("com.example"), RepositoryBrowser.getSubGroups (m_aEntry, "com"));
    assertEquals (List.of ("order", "order-rules", "order-sch", "order-xsd"),
                  RepositoryBrowser.getArtifacts (m_aEntry, "com.example"));
  }

  @Test
  public void testVersionsEqualScubaVersions ()
  {
    for (final String sArtifact : new String [] { "order", "order-rules", "order-sch", "order-xsd", "does-not-exist" })
    {
      final List <String> aExpected = _scubaVersions (m_aEntry, "com.example", sArtifact);
      final List <String> aActual = RepositoryBrowser.getVersions (m_aEntry, "com.example", sArtifact)
                                                     .stream ()
                                                     .map (RepositoryVersionInfo::getCoordinate)
                                                     .toList ();
      assertEquals (aExpected, aActual, sArtifact);
    }
    final List <RepositoryVersionInfo> aVersions = RepositoryBrowser.getVersions (m_aEntry, "com.example", "order");
    assertEquals (1, aVersions.size ());
    assertEquals ("com.example:order:1", aVersions.get (0).getCoordinate ());
    assertEquals ("1", aVersions.get (0).getVersion ());
    assertFalse (aVersions.get (0).isSnapshot ());
    assertTrue (aVersions.get (0).isLatest ());
    assertTrue (aVersions.get (0).isLatestRelease ());
    assertNotNull (aVersions.get (0).getPublishedDT ());

    assertTrue (RepositoryBrowser.getVersions (m_aEntry, "com.example", "does-not-exist").isEmpty ());
    assertTrue (RepositoryBrowser.getVersions (m_aEntry, "no.such.group", "order").isEmpty ());
  }

  @Test
  public void testExistsEqualsScubaExists () throws IOException
  {
    // ScubaUploader needs a writable repository, so use a copy - nothing is written
    _copyExample (m_aTempDir.resolve ("rw"));
    final RepositoryLoadResult aRW = _load ("rw", true, "rw");
    try
    {
      _checkExists (aRW.getEntryOfID ("rw"));
    }
    finally
    {
      aRW.close ();
    }
  }

  private void _checkExists (final RepositoryEntry aScubaEntry)
  {
    assertTrue (aScubaEntry.isOpen ());
    final ScubaUploader aScuba = new ScubaUploader (aScubaEntry.getStorage ().getRepoStorage ());
    final String [] aCoords = { "com.example:order:1",
                                "com.example:order-xsd:1",
                                "com.example:order-sch:1",
                                "com.example:order-rules:1",
                                "com.example:order:2",
                                "com.example:other:1",
                                "com.example:order:1:cls" };
    final String [] aExts = { ".ves", ".xsd", ".sch", ".status", ".txt" };
    int nExisting = 0;
    for (final String sCoord : aCoords)
    {
      final DVRCoordinate aCoord = RepositoryBrowser.parseStaticCoordinate (sCoord);
      assertNotNull (aCoord, sCoord);
      for (final String sExt : aExts)
      {
        final boolean bExpected = aScuba.existsResource (aCoord, sExt);
        assertTrue (bExpected == RepositoryBrowser.exists (m_aEntry, aCoord, sExt), sCoord + sExt);
        assertTrue (bExpected == RepositoryBrowser.lookup (m_aEntry, aCoord, sExt).isExisting (), sCoord + sExt);
        if (bExpected)
          nExisting++;
      }
    }
    // order.ves, order-xsd.xsd, order-sch.sch and order-rules.ves
    assertEquals (4, nExisting);
  }

  @Test
  public void testHash () throws Exception
  {
    final DVRCoordinate aCoord = RepositoryBrowser.parseStaticCoordinate ("com.example:order:1");
    final RepositoryArtefactInfo aInfo = RepositoryBrowser.lookup (m_aEntry, aCoord, ".ves");
    assertTrue (aInfo.isExisting ());
    assertEquals ("com.example:order:1", aInfo.getCoordinate ());
    assertEquals (".ves", aInfo.getFileExt ());

    // The stored hash is the content of the .sha256 file ...
    final Path aDir = new File (getClass ().getResource ("/example-repository/example-rules/com/example/order/1")
                                           .toURI ()).toPath ();
    assertEquals (Files.readString (aDir.resolve ("order-1.ves.sha256"), StandardCharsets.UTF_8).trim (),
                  aInfo.getSha256Hex ());
    // ... and equals the real SHA-256 of the payload
    final MessageDigest aMD = EMessageDigestAlgorithm.SHA_256.createMessageDigest ();
    assertEquals (StringHex.getHexEncoded (aMD.digest (Files.readAllBytes (aDir.resolve ("order-1.ves")))),
                  aInfo.getSha256Hex ());

    // Only for VES files the status file is reported - this one has none
    assertEquals (Boolean.FALSE, aInfo.getStatusExists ());
    assertNull (RepositoryBrowser.lookup (m_aEntry,
                                          RepositoryBrowser.parseStaticCoordinate ("com.example:order-xsd:1"),
                                          ".xsd").getStatusExists ());

    final RepositoryArtefactInfo aMissing = RepositoryBrowser.lookup (m_aEntry, aCoord, ".xsd");
    assertFalse (aMissing.isExisting ());
    assertNull (aMissing.getSha256Hex ());
  }

  @Test
  public void testParsing ()
  {
    assertNull (RepositoryBrowser.parseStaticCoordinate (null));
    assertNull (RepositoryBrowser.parseStaticCoordinate (""));
    assertNull (RepositoryBrowser.parseStaticCoordinate ("com.example:order"));
    assertNull (RepositoryBrowser.parseStaticCoordinate ("com.example:order:latest"));
    assertNotNull (RepositoryBrowser.parseStaticCoordinate ("com.example:order:1.0.0-SNAPSHOT"));
    assertEquals (".ves", RepositoryBrowser.normalizeFileExt ("ves"));
    assertEquals (".ves", RepositoryBrowser.normalizeFileExt (" .ves "));
    assertNull (RepositoryBrowser.normalizeFileExt (""));
    assertNull (RepositoryBrowser.normalizeFileExt ("."));
    assertNull (RepositoryBrowser.normalizeFileExt (null));
  }

  @Test
  public void testSnapshotMarking () throws IOException
  {
    // Copy the example and register a SNAPSHOT version in the ToC of "order"
    final Path aRepoDir = m_aTempDir.resolve ("repo");
    _copyExample (aRepoDir);
    Files.writeString (aRepoDir.resolve ("com/example/order/toc-diver.xml"),
                       "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                                                                             "<repotoc xmlns=\"urn:com:helger:diver:repotoc:v1.0\">\n" +
                                                                             "  <groupId>com.example</groupId>\n" +
                                                                             "  <artifactId>order</artifactId>\n" +
                                                                             "  <versioning>\n" +
                                                                             "    <latest>2-SNAPSHOT</latest>\n" +
                                                                             "    <latestRelease>1</latestRelease>\n" +
                                                                             "    <versions>\n" +
                                                                             "      <version published=\"2026-11-18T22:20:09.014Z\">1</version>\n" +
                                                                             "      <version published=\"2026-11-19T10:00:00.000Z\">2-SNAPSHOT</version>\n" +
                                                                             "    </versions>\n" +
                                                                             "  </versioning>\n" +
                                                                             "</repotoc>\n",
                       StandardCharsets.UTF_8);
    final RepositoryLoadResult aSnapResult = _load ("snap", false, "repo");
    try
    {
      final RepositoryEntry aEntry = aSnapResult.getEntryOfID ("snap");
      assertTrue (aEntry.isOpen ());
      final List <RepositoryVersionInfo> aVersions = RepositoryBrowser.getVersions (aEntry, "com.example", "order");
      assertEquals (List.of ("com.example:order:1", "com.example:order:2-SNAPSHOT"),
                    aVersions.stream ().map (RepositoryVersionInfo::getCoordinate).toList ());
      assertEquals (_scubaVersions (aEntry, "com.example", "order"),
                    aVersions.stream ().map (RepositoryVersionInfo::getCoordinate).toList ());
      assertFalse (aVersions.get (0).isSnapshot ());
      assertTrue (aVersions.get (0).isLatestRelease ());
      assertFalse (aVersions.get (0).isLatest ());
      assertTrue (aVersions.get (1).isSnapshot ());
      assertTrue (aVersions.get (1).isLatest ());
      assertFalse (aVersions.get (1).isLatestRelease ());
    }
    finally
    {
      aSnapResult.close ();
    }
  }

  @Test
  public void testNotOpenRepository ()
  {
    // A repository that is not open cannot be browsed
    final RepositoryLoadResult aBroken = RepositoryLoader.load (m_aTempDir.resolve ("missing.xml").toString (),
                                                                ConfigFactory.getDefaultConfig ());
    assertTrue (aBroken.getAllEntries ().isEmpty ());
    final RepositoryEntry aClosed = new RepositoryEntry ("x",
                                                         "localfs",
                                                         null,
                                                         false,
                                                         ERepositoryAccess.NO,
                                                         ERepositoryAccess.NO,
                                                         new com.helger.collection.commons.CommonsArrayList <> (com.helger.phorm.uploader.text.LocalizedMessage.plain ("failed")),
                                                         new com.helger.collection.commons.CommonsArrayList <> (),
                                                         null);
    assertFalse (RepositoryBrowser.canEnumerate (aClosed));
    assertThrows (RepositoryBrowseException.class, () -> RepositoryBrowser.getTopLevelGroups (aClosed));
    assertThrows (RepositoryBrowseException.class, () -> RepositoryBrowser.getVersions (aClosed, "a", "b"));
    assertEquals (ERepositoryAccess.NO, RepositoryProber.probe (aClosed, 1000).getReadable ());
  }

  @Test
  public void testProbeOfLocalRepository ()
  {
    // The example repository has a top-level ToC, so it can be probed
    final RepositoryProbeResult aProbe = RepositoryProber.probe (m_aEntry, 5000);
    assertEquals (ERepositoryAccess.YES, aProbe.getReadable ());
    assertFalse (aProbe.getMessage ().isEmpty ());
  }

  @Test
  public void testRepositoryWithoutTopToc () throws IOException
  {
    _copyExample (m_aTempDir.resolve ("notoc"));
    final Path aConfig = m_aTempDir.resolve ("repositories-notoc.xml");
    Files.writeString (aConfig,
                       "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                                "<repositories xmlns=\"urn:fdc:com:helger:diver:repoconfig:v1.0\">\n" +
                                "  <repository id=\"notoc\" type=\"localfs\">\n" +
                                "    <property name=\"basedir\">notoc</property>\n" +
                                "  </repository>\n" +
                                "</repositories>\n",
                       StandardCharsets.UTF_8);
    final RepositoryLoadResult aNoToc = RepositoryLoader.load (aConfig.toString (), ConfigFactory.getDefaultConfig ());
    try
    {
      final RepositoryEntry aEntry = aNoToc.getEntryOfID ("notoc");
      assertTrue (aEntry.isOpen ());
      // Cannot list groups, but versions and lookups work
      assertFalse (RepositoryBrowser.canEnumerate (aEntry));
      assertThrows (RepositoryBrowseException.class, () -> RepositoryBrowser.getTopLevelGroups (aEntry));
      assertEquals (1, RepositoryBrowser.getVersions (aEntry, "com.example", "order").size ());
      assertEquals (ERepositoryAccess.UNKNOWN, RepositoryProber.probe (aEntry, 1000).getReadable ());
    }
    finally
    {
      aNoToc.close ();
    }
  }
}
