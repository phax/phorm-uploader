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

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.helger.diver.api.coord.DVRCoordinate;

/**
 * Test class for class {@link WormPolicy}.
 *
 * @author Philip Helger
 */
public final class WormPolicyTest
{
  @Test
  public void testNeverDelete ()
  {
    assertFalse (WormPolicy.isDeleteAllowed ());
  }

  @Test
  public void testSnapshotQualifierOfTheVersion () throws Exception
  {
    // Only the version qualifier counts
    for (final String sVersion : new String [] { "1-SNAPSHOT",
                                                 "1.0-SNAPSHOT",
                                                 "1.0.0-SNAPSHOT",
                                                 "1.0.0.SNAPSHOT",
                                                 "1.0.0-snapshot",
                                                 "1.0.0-Snapshot" })
    {
      final DVRCoordinate aCoord = DVRCoordinate.create ("com.example", "a", sVersion);
      assertTrue (WormPolicy.isSnapshot (aCoord), sVersion);
      assertTrue (WormPolicy.isOverwriteAllowed (aCoord, ".xsd"), sVersion);
    }
  }

  @Test
  public void testReleasesAreNotOverwritable () throws Exception
  {
    for (final String sVersion : new String [] { "1", "1.0.0", "2.3.4", "1.0.0-alpha", "1.0.0-rc1", "1.0.0-SNAPSHOTS" })
    {
      final DVRCoordinate aCoord = DVRCoordinate.create ("com.example", "a", sVersion);
      assertFalse (WormPolicy.isSnapshot (aCoord), sVersion);
      assertFalse (WormPolicy.isOverwriteAllowed (aCoord, ".xsd"), sVersion);
      assertFalse (WormPolicy.isOverwriteAllowed (aCoord, ".ves"), sVersion);
    }
  }

  @Test
  public void testSnapshotIsNotTheClassifier () throws Exception
  {
    // The 4th part of the coordinate is the classifier, it never makes a release overwritable
    final DVRCoordinate aCoord = DVRCoordinate.create ("com.example", "a", "1.0.0", "SNAPSHOT");
    assertFalse (WormPolicy.isSnapshot (aCoord));
    assertFalse (WormPolicy.isOverwriteAllowed (aCoord, ".xsd"));
  }

  @Test
  public void testPseudoVersionIsNotOverwritable () throws Exception
  {
    final DVRCoordinate aCoord = DVRCoordinate.create ("com.example", "a", "1.0.0").getWithVersionLatest ();
    assertFalse (WormPolicy.isSnapshot (aCoord));
    assertFalse (WormPolicy.isOverwriteAllowed (aCoord, ".xsd"));
  }

  @Test
  public void testStatusFilesAreExempt () throws Exception
  {
    final DVRCoordinate aRelease = DVRCoordinate.create ("com.example", "a", "1.0.0");
    for (final String sExt : new String [] { ".status", "status", ".STATUS", ".Status" })
    {
      assertTrue (WormPolicy.isStatusFile (sExt), sExt);
      assertTrue (WormPolicy.isOverwriteAllowed (aRelease, sExt), sExt);
    }
    assertFalse (WormPolicy.isStatusFile (null));
    assertFalse (WormPolicy.isStatusFile (""));
    assertFalse (WormPolicy.isStatusFile (".ves"));
    assertFalse (WormPolicy.isStatusFile (".statuses"));
    assertFalse (WormPolicy.isOverwriteAllowed (aRelease, null));
  }
}
