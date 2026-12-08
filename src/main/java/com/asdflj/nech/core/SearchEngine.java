package com.asdflj.nech.core;

/**
 * Minimal platform-independent search interface.
 *
 * <p>
 * NEI/JEI/EMI/vanilla adapters only need to provide the target text and the raw
 * query; the matching implementation can stay in the shared core.
 * </p>
 */
public interface SearchEngine {

    boolean matches(String text, String query);
}
