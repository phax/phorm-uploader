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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.helger.config.ConfigFactory;
import com.helger.config.IConfig;

/**
 * Test class for class {@link RepositoryLoader}.
 *
 * @author Philip Helger
 */
public final class RepositoryLoaderTest
{
  private static final IConfig CONFIG = ConfigFactory.getDefaultConfig ();

  @TempDir
  private Path m_aTempDir;

  private String _writeConfig (final String sRepositories) throws IOException
  {
    final Path aFile = m_aTempDir.resolve ("repositories.xml");
    Files.writeString (aFile,
                       "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                             "<repositories xmlns=\"urn:fdc:com:helger:diver:repoconfig:v1.0\">\n" +
                             sRepositories +
                             "\n</repositories>\n",
                       StandardCharsets.UTF_8);
    return aFile.toString ();
  }

  private static List <String> _listFiles (final Path aDir) throws IOException
  {
    try (Stream <Path> aStream = Files.walk (aDir))
    {
      return aStream.map (x -> aDir.relativize (x) + ":" + (Files.isRegularFile (x) ? x.toFile ().length () : -1)).sorted ().toList ();
    }
  }

  @Test
  public void testNoConfiguration ()
  {
    for (final String sPath : new String [] { null, "", "  " })
    {
      final RepositoryLoadResult aResult = RepositoryLoader.load (sPath, CONFIG);
      assertFalse (aResult.isConfigured ());
      assertNull (aResult.getConfigFile ());
      assertTrue (aResult.getAllEntries ().isEmpty ());
      assertTrue (aResult.getAllErrors ().isEmpty ());
    }
  }

  @Test
  public void testMissingConfigurationFile ()
  {
    final RepositoryLoadResult aResult = RepositoryLoader.load (m_aTempDir.resolve ("does-not-exist.xml").toString (), CONFIG);
    assertTrue (aResult.isConfigured ());
    assertTrue (aResult.getAllEntries ().isEmpty ());
    assertEquals (1, aResult.getAllErrors ().size ());
    assertTrue (aResult.getAllErrors ().get (0).contains ("does not exist"));
  }

  @Test
  public void testBrokenConfigurationFile () throws IOException
  {
    final Path aFile = m_aTempDir.resolve ("broken.xml");
    Files.writeString (aFile, "<repositories xmlns=\"urn:fdc:com:helger:diver:repoconfig:v1.0\"><repository", StandardCharsets.UTF_8);
    final RepositoryLoadResult aResult = RepositoryLoader.load (aFile.toString (), CONFIG);
    assertTrue (aResult.isConfigured ());
    assertTrue (aResult.getAllEntries ().isEmpty ());
    assertFalse (aResult.getAllErrors ().isEmpty ());
  }

  @Test
  public void testEmptyConfiguration () throws IOException
  {
    final RepositoryLoadResult aResult = RepositoryLoader.load (_writeConfig (""), CONFIG);
    assertTrue (aResult.isConfigured ());
    assertTrue (aResult.getAllEntries ().isEmpty ());
    assertTrue (aResult.getAllErrors ().isEmpty ());
  }

  @Test
  public void testExampleRepositoryIsOpenedReadOnlyAndNotModified () throws URISyntaxException, IOException
  {
    final File aConfigFile = new File (getClass ().getResource ("/example-repository/repositories.xml").toURI ());
    final Path aRepoDir = aConfigFile.getParentFile ().toPath ();
    final List <String> aBefore = _listFiles (aRepoDir);

    final RepositoryLoadResult aResult = RepositoryLoader.load (aConfigFile.getPath (), CONFIG);
    assertTrue (aResult.getAllErrors ().isEmpty ());
    assertEquals (1, aResult.getAllEntries ().size ());

    final RepositoryEntry aEntry = aResult.getEntryOfID ("example-rules");
    assertNotNull (aEntry);
    assertEquals ("localfs", aEntry.getType ());
    assertTrue (aEntry.isOpen ());
    assertTrue (aEntry.getAllErrors ().isEmpty ());
    assertTrue (aEntry.getLocation ().endsWith ("example-rules"));
    assertEquals (ERepositoryAccess.YES, aEntry.getReadable ());
    // Not configured as writable
    assertFalse (aEntry.isWritableConfigured ());
    assertEquals (ERepositoryAccess.NO, aEntry.getWritable ());
    assertTrue (aEntry.getStorage ().hasTopTocService ());
    assertFalse (aEntry.getStorage ().getRepoStorage ().canWrite ());

    aResult.close ();
    assertEquals (aBefore, _listFiles (aRepoDir));
  }

  @Test
  public void testWritableLocalRepositoryIsNeverDeletable () throws IOException
  {
    final Path aRepoDir = Files.createDirectory (m_aTempDir.resolve ("repo"));
    final RepositoryLoadResult aResult = RepositoryLoader.load (_writeConfig ("<repository id=\"w\" type=\"localfs\" writable=\"true\" deletable=\"true\" verifyHash=\"false\">" +
                                                                              "<property name=\"basedir\">repo</property></repository>"),
                                                                CONFIG);
    final RepositoryEntry aEntry = aResult.getEntryOfID ("w");
    assertNotNull (aEntry);
    assertTrue (aEntry.isOpen ());
    assertTrue (aEntry.isWritableConfigured ());
    assertEquals (ERepositoryAccess.YES, aEntry.getWritable ());
    assertEquals (aRepoDir.toAbsolutePath ().toString (), new File (aEntry.getLocation ()).getAbsolutePath ());
    // As the CLI: the uploader never deletes and always verifies the hash
    assertTrue (aEntry.getStorage ().getDefinition ().getDeletable ().isDeleteDisabled ());
    assertTrue (aEntry.getStorage ().getDefinition ().isVerifyHash ());
    assertTrue (aEntry.getStorage ().getRepoStorage ().canWrite ());
    assertFalse (aEntry.getStorage ().getRepoStorage ().canDelete ());
    aResult.close ();
  }

  @Test
  public void testMissingBaseDirectoryIsNotCreated () throws IOException
  {
    final RepositoryLoadResult aResult = RepositoryLoader.load (_writeConfig ("<repository id=\"missing\" type=\"localfs\" writable=\"true\">" +
                                                                              "<property name=\"basedir\">missing-dir</property></repository>"),
                                                                CONFIG);
    final RepositoryEntry aEntry = aResult.getEntryOfID ("missing");
    assertNotNull (aEntry);
    assertFalse (aEntry.isOpen ());
    assertEquals (ERepositoryAccess.NO, aEntry.getReadable ());
    assertEquals (ERepositoryAccess.NO, aEntry.getWritable ());
    assertEquals (1, aEntry.getAllErrors ().size ());
    assertTrue (aEntry.getAllErrors ().get (0).contains ("does not exist"));
    assertFalse (Files.exists (m_aTempDir.resolve ("missing-dir")));
  }

  @Test
  public void testFailingRepositoriesDoNotAffectTheOthers () throws IOException
  {
    Files.createDirectory (m_aTempDir.resolve ("good"));
    final RepositoryLoadResult aResult = RepositoryLoader.load (_writeConfig ("<repository id=\"bad-dir\" type=\"localfs\"><property name=\"basedir\">nope</property></repository>\n" +
                                                                              "<repository id=\"bad-type\" type=\"ftp\"/>\n" +
                                                                              "<repository id=\"no-basedir\" type=\"localfs\"/>\n" +
                                                                              "<repository id=\"good\" type=\"localfs\"><property name=\"basedir\">good</property></repository>"),
                                                                CONFIG);
    assertTrue (aResult.getAllErrors ().isEmpty ());
    final List <RepositoryEntry> aEntries = aResult.getAllEntries ();
    assertEquals (4, aEntries.size ());

    assertFalse (aEntries.get (0).isOpen ());
    assertFalse (aEntries.get (1).isOpen ());
    assertTrue (aEntries.get (1).getAllErrors ().get (0).contains ("unsupported type"));
    assertFalse (aEntries.get (2).isOpen ());
    assertTrue (aEntries.get (2).getAllErrors ().get (0).contains ("basedir"));
    assertTrue (aEntries.get (3).isOpen ());
    aResult.close ();
  }

  @Test
  public void testDuplicateRepositoryIDIsRefusedByTheSchema () throws IOException
  {
    Files.createDirectory (m_aTempDir.resolve ("good"));
    final RepositoryLoadResult aResult = RepositoryLoader.load (_writeConfig ("<repository id=\"good\" type=\"localfs\"><property name=\"basedir\">good</property></repository>\n" +
                                                                              "<repository id=\"good\" type=\"localfs\"><property name=\"basedir\">good</property></repository>"),
                                                                CONFIG);
    // The whole file is refused
    assertTrue (aResult.getAllEntries ().isEmpty ());
    assertFalse (aResult.getAllErrors ().isEmpty ());
  }

  @Test
  public void testHttpRepositoryDoesNotRevealSecrets () throws IOException
  {
    final RepositoryLoadResult aResult = RepositoryLoader.load (_writeConfig ("<repository id=\"h\" type=\"http\" writable=\"true\">" +
                                                                              "<property name=\"url\">https://user:secret-pw@example.org:8443/repo/?token=secret-token#frag</property></repository>\n" +
                                                                              "<repository id=\"ro\" type=\"http\">" +
                                                                              "<property name=\"url\">https://example.org/repo</property></repository>"),
                                                                CONFIG);
    final RepositoryEntry aEntry = aResult.getEntryOfID ("h");
    assertNotNull (aEntry);
    assertTrue (aEntry.isOpen (), aEntry.getAllErrors ().toString ());
    assertEquals ("https://example.org:8443/repo/", aEntry.getLocation ());
    // Nothing is accessed while loading
    assertEquals (ERepositoryAccess.UNKNOWN, aEntry.getReadable ());
    assertEquals (ERepositoryAccess.UNKNOWN, aEntry.getWritable ());
    assertEquals (ERepositoryAccess.NO, aResult.getEntryOfID ("ro").getWritable ());
    aResult.close ();
  }

  @Test
  public void testHttpRepositoryErrors () throws IOException
  {
    final RepositoryLoadResult aResult = RepositoryLoader.load (_writeConfig ("<repository id=\"insecure\" type=\"http\">" +
                                                                              "<property name=\"url\">http://user:secret-pw@example.org/repo</property></repository>\n" +
                                                                              "<repository id=\"nokey\" type=\"http\">" +
                                                                              "<property name=\"url\">https://example.org/repo</property>" +
                                                                              "<property name=\"username\">me</property>" +
                                                                              "<property name=\"password-key\">phorm.uploader.test.no-such-key</property></repository>\n" +
                                                                              "<repository id=\"nourl\" type=\"http\"/>"),
                                                                CONFIG);
    for (final String sID : new String [] { "insecure", "nokey", "nourl" })
    {
      final RepositoryEntry aEntry = aResult.getEntryOfID (sID);
      assertNotNull (aEntry);
      assertFalse (aEntry.isOpen (), sID);
      assertFalse (aEntry.getAllErrors ().isEmpty (), sID);
      // No secret and no user info in any message or location
      assertFalse (aEntry.getAllErrors ().toString ().contains ("secret-pw"), sID);
      if (aEntry.getLocation () != null)
        assertFalse (aEntry.getLocation ().contains ("secret-pw"), sID);
    }
    assertEquals ("http://example.org/repo", aResult.getEntryOfID ("insecure").getLocation ());
  }

  @Test
  public void testS3RepositoryConfiguration () throws IOException
  {
    final RepositoryLoadResult aResult = RepositoryLoader.load (_writeConfig ("<repository id=\"s3\" type=\"aws-s3\" writable=\"true\">" +
                                                                              "<property name=\"bucket\">my-bucket</property>" +
                                                                              "<property name=\"prefix\">rules/</property>" +
                                                                              "<property name=\"region\">eu-central-1</property>" +
                                                                              "<property name=\"endpoint\">https://key:secret-key@s3.example.org/?x=secret-query</property></repository>\n" +
                                                                              "<repository id=\"nobucket\" type=\"aws-s3\"/>"),
                                                                CONFIG);
    final RepositoryEntry aEntry = aResult.getEntryOfID ("s3");
    assertNotNull (aEntry);
    assertTrue (aEntry.isOpen (), aEntry.getAllErrors ().toString ());
    assertEquals ("s3://my-bucket/rules/ (endpoint https://s3.example.org/)", aEntry.getLocation ());
    assertEquals (ERepositoryAccess.UNKNOWN, aEntry.getReadable ());
    assertEquals (ERepositoryAccess.UNKNOWN, aEntry.getWritable ());

    final RepositoryEntry aNoBucket = aResult.getEntryOfID ("nobucket");
    assertFalse (aNoBucket.isOpen ());
    assertNull (aNoBucket.getLocation ());
    aResult.close ();
  }
}
