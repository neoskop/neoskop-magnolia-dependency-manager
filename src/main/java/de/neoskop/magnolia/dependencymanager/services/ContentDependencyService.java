package de.neoskop.magnolia.dependencymanager.services;

import info.magnolia.dam.api.ItemKey;

import javax.jcr.Node;
import javax.jcr.RepositoryException;
import java.util.Map;
import java.util.Set;

public interface ContentDependencyService {
    /**
     * Retrieves all assets and pages the given page or any child pages depend upon
     *
     * @param pageNodePath    The path of the node of the page to retrieve all dependencies for
     * @param includeSubpages if true all dependencies of sub pages are gathered as well
     * @return A map associating pages with adjacent dependencies
     * @throws RepositoryException if the given node could not be found or no adjacent node with type mgnl:page could be found
     */
    Map<NodeHolder, Set<Node>> retrieveDependentResources(String pageNodePath, boolean includeSubpages) throws RepositoryException;

    /**
     * Retrieves all pages that link to <code>pageNode</code>.
     *
     * @param pageNode the node of the page to check links for
     * @return a set of page nodes (wrapped as {@link NodeHolder})
     * @throws RepositoryException when executing JCR-SQL query fails
     */
    Set<NodeHolder> retrieveDependentPages(Node pageNode) throws RepositoryException;

    /**
     * Retrieves assets which are not linked by any page
     *
     * @param filter a RegEx pattern to filter path for
     * @return a set of assets (wrapped as {@link AssetHolder})
     * @throws RepositoryException when executing of any JCR-SQL query fails
     */
    Set<AssetHolder> retrieveOrphanedAssets(String filter) throws RepositoryException;

    /**
     * Deletes and publishes deletion of all given assets
     *
     * @param selectedAssetUuids a set of {@link ItemKey} of the assets to delete
     * @throws RepositoryException
     */
    void deleteAndPublishAssets(Set<ItemKey> selectedAssetUuids) throws RepositoryException;

    /**
     * Deletes given assets
     *
     * @param selectedAssetUuids a set of {@link ItemKey} of the assets to delete
     * @throws RepositoryException
     */
    void markAssetsDeleted(Set<ItemKey> selectedAssetUuids) throws RepositoryException;
}
