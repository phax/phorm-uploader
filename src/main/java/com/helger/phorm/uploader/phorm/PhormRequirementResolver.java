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
package com.helger.phorm.uploader.phorm;

import java.util.function.Supplier;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.base.enforce.ValueEnforcer;
import com.helger.diagnostics.error.SingleError;
import com.helger.diagnostics.error.list.ErrorList;
import com.helger.diver.api.coord.DVRCoordinate;
import com.helger.phive.api.executorset.IValidationExecutorSet;
import com.helger.phive.api.executorset.ValidationExecutorSet;
import com.helger.phive.api.executorset.status.ValidationExecutorSetStatus;
import com.helger.phive.api.source.IValidationSource;
import com.helger.phive.ves.engine.load.IVESRequirementResolver;
import com.helger.phive.ves.engine.load.LoadedVES;

/**
 * Resolves the <code>requires</code> of a VES that is not contained in the repository to a rule set
 * that is built into phorm. The uploader never executes a validation - phorm does - so the resolver
 * only has to confirm that the VESID exists in phorm: it returns an executor set with the VESID and
 * without executors. This is enough for the content check of ph-scuba and phive when a VES is
 * uploaded (the VES is loaded with its requirements, but never used to validate).
 *
 * @author Philip Helger
 */
public final class PhormRequirementResolver implements IVESRequirementResolver
{
  private static final Logger LOGGER = LoggerFactory.getLogger (PhormRequirementResolver.class);

  private final Supplier <PhormVESIDList> m_aListSupplier;

  /**
   * Constructor.
   *
   * @param aListSupplier
   *        Provides the (possibly cached) list of VESIDs of phorm. May not be <code>null</code>.
   */
  public PhormRequirementResolver (@NonNull final Supplier <PhormVESIDList> aListSupplier)
  {
    ValueEnforcer.notNull (aListSupplier, "ListSupplier");
    m_aListSupplier = aListSupplier;
  }

  /**
   * Check whether a static VESID is built into phorm.
   *
   * @param aVESID
   *        The VESID to check. May not be <code>null</code>.
   * @return The result, never <code>null</code>.
   */
  @NonNull
  public EBuiltInVESCheck check (@NonNull final DVRCoordinate aVESID)
  {
    ValueEnforcer.notNull (aVESID, "VESID");
    final PhormVESIDList aList = m_aListSupplier.get ();
    if (!aList.isAvailable ())
      return EBuiltInVESCheck.UNAVAILABLE;
    return aList.containsBuiltIn (aVESID) ? EBuiltInVESCheck.FOUND : EBuiltInVESCheck.NOT_FOUND;
  }

  /**
   * @return The reason why the rule sets built into phorm are not available right now or
   *         <code>null</code> if they are available.
   */
  @Nullable
  public String getUnavailableMessage ()
  {
    return m_aListSupplier.get ().getMessage ();
  }

  @Nullable
  public IValidationExecutorSet <? extends IValidationSource> resolveRequirement (final LoadedVES.@NonNull RequiredVES aRequiredVES,
                                                                                  @NonNull final ErrorList aErrorList)
  {
    final DVRCoordinate aVESID = aRequiredVES.getRequiredVESID ();
    if (!aVESID.getVersionObj ().isStaticVersion ())
    {
      aErrorList.add (SingleError.builderError ()
                                 .errorText ("The required VESID '" +
                                             aVESID.getAsSingleID () +
                                             "' has a pseudo version and cannot be resolved against the rule sets built into phorm")
                                 .build ());
      return null;
    }

    return switch (check (aVESID))
    {
      case FOUND ->
      {
        LOGGER.info ("The required VESID '" + aVESID.getAsSingleID () + "' is built into phorm");
        yield new ValidationExecutorSet <> (aVESID,
                                                                      aVESID.getAsSingleID (),
                                                                      ValidationExecutorSetStatus.createValidNow ());
      }
      case UNAVAILABLE ->
      {
        aErrorList.add (SingleError.builderError ()
                                   .errorText ("The required VESID '" +
                                               aVESID.getAsSingleID () +
                                               "' is not contained in the repository and the rule sets built into phorm are not available: " +
                                               m_aListSupplier.get ().getMessage ())
                                   .build ());
        yield null;
      }
      default ->
      {
        aErrorList.add (SingleError.builderError ()
                                   .errorText ("The required VESID '" +
                                               aVESID.getAsSingleID () +
                                               "' is neither contained in the repository nor built into phorm")
                                   .build ());
        yield null;
      }
    };
  }
}
