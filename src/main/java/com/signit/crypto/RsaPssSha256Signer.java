package com.signit.crypto;

import java.security.GeneralSecurityException;
import java.security.Signature;
import java.security.spec.MGF1ParameterSpec;
import java.security.spec.PSSParameterSpec;

/**
 * Concrete {@link AbstractCryptoSigner} implementing RSASSA-PSS with SHA-256,
 * MGF1-SHA256, and a 32-byte salt length.
 */
public class RsaPssSha256Signer extends AbstractCryptoSigner {

    public static final String ALGORITHM_LABEL = "RSASSA-PSS (SHA-256)";
    private static final PSSParameterSpec PSS_SPEC =
            new PSSParameterSpec("SHA-256", "MGF1", MGF1ParameterSpec.SHA256, 32, 1);

    @Override
    public String getAlgorithmName() {
        return ALGORITHM_LABEL;
    }

    @Override
    protected Signature createSignatureInstance() throws GeneralSecurityException {
        Signature signature = Signature.getInstance("RSASSA-PSS");
        signature.setParameter(PSS_SPEC);
        return signature;
    }
}
