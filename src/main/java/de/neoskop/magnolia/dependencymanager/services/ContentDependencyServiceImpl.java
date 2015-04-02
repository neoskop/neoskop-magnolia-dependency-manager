package de.neoskop.magnolia.dependencymanager.services;

import com.google.common.collect.Maps;
import com.google.common.collect.Sets;
import info.magnolia.cms.util.QueryUtil;
import info.magnolia.commands.CommandsManager;
import info.magnolia.commands.impl.MarkNodeAsDeletedCommand;
import info.magnolia.context.Context;
import info.magnolia.context.MgnlContext;
import info.magnolia.dam.api.Asset;
import info.magnolia.dam.api.AssetProvider;
import info.magnolia.dam.api.AssetProviderRegistry;
import info.magnolia.dam.api.ItemKey;
import info.magnolia.dam.jcr.DamConstants;
import info.magnolia.dam.jcr.JcrAsset;
import info.magnolia.dam.jcr.JcrAssetProvider;
import info.magnolia.jcr.util.NodeTypes;
import info.magnolia.repository.RepositoryConstants;
import org.apache.commons.lang3.StringUtils;

import javax.inject.Inject;
import javax.jcr.*;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import java.util.stream.Collectors;

public class ContentDependencyServiceImpl implements ContentDependencyService {
    private final AssetProviderRegistry assetProviderRegistry;
    private final CommandsManager commandsManager;

    @Inject
    public ContentDependencyServiceImpl(AssetProviderRegistry assetProviderRegistry, CommandsManager commandsManager) {
        this.assetProviderRegistry = assetProviderRegistry;
        this.commandsManager = commandsManager;
    }

    public Map<NodeHolder, Set<Node>> retrieveDependentResources(String pageNodePath, boolean includeSubpages)
            throws RepositoryException {
        Session session = MgnlContext.getInstance().getJCRSession(RepositoryConstants.WEBSITE);
        Node pageNode = session.getNode(pageNodePath);
        Set<Node> childNodes = retrieveAllDescendants(pageNode);

        if (!includeSubpages) {
            pruneSubpages(pageNode, childNodes);
        }

        return findDependendantResources(childNodes);
    }

    @Override
    public Set<NodeHolder> retrieveDependentPages(Node pageNode) throws RepositoryException {
        Set<NodeHolder> result = Sets.newHashSet();
        String uuid = pageNode.getProperty("jcr:uuid").getString();

        String query = "SELECT * FROM [nt:base] AS node WHERE CONTAINS(node.*, '" + uuid + "')";
        NodeIterator nodes = QueryUtil.search(RepositoryConstants.WEBSITE, query, "JCR-SQL2", "nt:base");

        while (nodes.hasNext()) {
            Node parentPage = findNearestPageOfNode(nodes.nextNode());

            if (!parentPage.getPath().equals(pageNode.getPath())) {
                result.add(new NodeHolder(parentPage, true));
            }
        }

        return result;
    }

    @Override
    public Set<AssetHolder> retrieveOrphanedAssets(String filter) throws RepositoryException {
        Set<AssetHolder> assets = retrieveAllAssets();

        if (StringUtils.isNotBlank(filter)) {
            try {
                final Pattern filterPattern = Pattern.compile(".*" + filter + ".*", Pattern.CASE_INSENSITIVE);
                assets = assets.stream().filter(a -> filterPattern.matcher(a.getAsset().getPath()).matches()).collect(Collectors.toSet());
            } catch (PatternSyntaxException e) {
                return Sets.newHashSet();
            }
        }

        filterUsedAssets(assets);
        return assets;
    }

    @Override
    public void deleteAndPublishAssets(Set<ItemKey> selectedAssetUuids) throws RepositoryException {
        Set<ItemKey> deletedAssetsUUIDs = sendCommandForAssets("markAsDeleted", retrieveAssetsByUUIDs(selectedAssetUuids));
        sendCommandForAssets("activate", retrieveAssetsByUUIDs(deletedAssetsUUIDs));
    }

    private void filterUsedAssets(Set<AssetHolder> assets) throws RepositoryException {
        for (Iterator<AssetHolder> iterator = assets.iterator(); iterator.hasNext(); ) {
            AssetHolder asset = iterator.next();
            String uuid = asset.getAsset().getItemKey().getAssetId();
            String query = "SELECT * FROM [nt:base] AS node WHERE CONTAINS(node.*, '" + uuid + "')";
            NodeIterator nodes = QueryUtil.search(RepositoryConstants.WEBSITE, query, "JCR-SQL2", "nt:base");

            if (nodes.hasNext()) {
                iterator.remove();
            }
        }
    }

    @Override
    public void markAssetsDeleted(Set<ItemKey> selectedAssetUuids) throws RepositoryException {
        Set<Asset> assets = retrieveAssetsByUUIDs(selectedAssetUuids);
        sendCommandForAssets("markAsDeleted", assets);
    }

    private Set<ItemKey> sendCommandForAssets(String command, Set<Asset> assets) throws RepositoryException {
        Set<ItemKey> deletedAssetUUIDs = Sets.newHashSet();

        for (Asset asset : assets) {
            if (asset instanceof JcrAsset) {
                Node node = ((JcrAsset) asset).getNode();

                Map<String, Object> params = new HashMap<>();
                params.put(Context.ATTRIBUTE_REPOSITORY, node.getSession().getWorkspace().getName());
                params.put(Context.ATTRIBUTE_PATH, node.getParent().getPath());
                params.put(Context.ATTRIBUTE_UUID, node.getParent().getIdentifier());
                params.put(MarkNodeAsDeletedCommand.DELETED_NODE_PROP_NAME, node.getName());

                try {
                    commandsManager.executeCommand(command, params);
                    deletedAssetUUIDs.add(asset.getItemKey());
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        }

        return deletedAssetUUIDs;
    }

    private Set<Asset> retrieveAssetsByUUIDs(Set<ItemKey> selectedAssetUuids) {
        return selectedAssetUuids.stream().map(ik -> {
            try {
                return assetProviderRegistry.getProviderFor(ik).getAsset(ik);
            } catch (AssetProvider.AssetNotFoundException e) {
                return null;
            }
        }).filter(a -> a != null).collect(Collectors.toSet());
    }

    private Set<AssetHolder> retrieveAllAssets() throws RepositoryException {
        Set<AssetHolder> result = new TreeSet<>();
        String query = "SELECT * FROM [mgnl:asset]";
        NodeIterator nodes = QueryUtil.search(DamConstants.WORKSPACE, query, "JCR-SQL2", "mgnl:asset");

        while (nodes.hasNext()) {
            Node node = nodes.nextNode();
            JcrAssetProvider assetProvider = (JcrAssetProvider) assetProviderRegistry.getProviderById("jcr");
            result.add(new AssetHolder(new JcrAsset(assetProvider, node)));
        }

        return result;
    }

    private Set<Node> retrieveAllDescendants(Node parent) throws RepositoryException {
        HashSet<Node> result = Sets.newHashSet();
        NodeIterator nodeIterator = parent.getNodes();

        while (nodeIterator.hasNext()) {
            Node childNode = nodeIterator.nextNode();
            result.add(childNode);
            result.addAll(retrieveAllDescendants(childNode));
        }

        return result;
    }

    private Map<NodeHolder, Set<Node>> findDependendantResources(Set<Node> childNodes) throws RepositoryException {
        Map<NodeHolder, Set<Node>> result = Maps.newHashMap();

        for (Node childNode : childNodes) {
            PropertyIterator propertiyIt = childNode.getProperties();

            while (propertiyIt.hasNext()) {
                Property property = propertiyIt.nextProperty();

                if (property.getName().equalsIgnoreCase("jcr:uuid")) {
                    continue;
                }

                try {
                    String value = property.getString();

                    if (value.startsWith("jcr:")) {
                        findNodeByUUIDAndAddToResult(DamConstants.WORKSPACE, result, childNode,
                                value.substring(4));
                    } else if (value.matches("^\\w{8}(-\\w{4}){3}-\\w{12}?$")) {
                        findNodeByUUIDAndAddToResult(RepositoryConstants.WEBSITE, result, childNode, value);
                    } else {
                        checkRichtextDependencies(result, childNode, value);
                    }
                } catch (ValueFormatException ignored) {
                }
            }
        }

        return result;
    }

    private void checkRichtextDependencies(Map<NodeHolder, Set<Node>> result, Node childNode, String value) throws RepositoryException {
        Pattern uuidPattern = Pattern.compile("uuid:\\{(\\w{8}(-\\w{4}){3}-\\w{12}?)\\},repository:\\{(website|dam)\\}");
        Matcher uuidMatcher = uuidPattern.matcher(value);

        while (uuidMatcher.find()) {
            findNodeByUUIDAndAddToResult(uuidMatcher.group(3), result, childNode, uuidMatcher.group(1));
        }
    }

    private void findNodeByUUIDAndAddToResult(String workspace, Map<NodeHolder, Set<Node>> result, Node childNode, String uuid) throws RepositoryException {
        String query = "select * from [nt:base] where [jcr:uuid] = '" + uuid + "'";
        NodeIterator pageNodes = QueryUtil.search(workspace, query, "JCR-SQL2", "nt:base");

        while (pageNodes.hasNext()) {
            Node pageNode = pageNodes.nextNode();
            Node parentPage = findNearestPageOfNode(childNode);
            addNodeToResultMap(result, parentPage, pageNode, workspace.equals(RepositoryConstants.WEBSITE));
        }
    }

    private void addNodeToResultMap(Map<NodeHolder, Set<Node>> result, Node parentPage, Node node, boolean isPage)
            throws RepositoryException {
        NodeHolder nodeHolder = new NodeHolder(node, isPage);

        if (result.containsKey(nodeHolder)) {
            Set<Node> listedNodes = result.get(nodeHolder);
            listedNodes.add(parentPage);
        } else {
            result.put(nodeHolder, Sets.newHashSet(parentPage));
        }
    }

    private Node findNearestPageOfNode(Node node) throws RepositoryException {
        Node currentNode = node;

        while (currentNode != null) {
            if (currentNode.isNodeType(NodeTypes.Page.NAME)) {
                return currentNode;
            }

            currentNode = currentNode.getParent();
        }

        throw new ItemNotFoundException();
    }

    private void pruneSubpages(Node pageNode, Set<Node> childNodes) throws RepositoryException {
        for (Iterator<Node> iterator = childNodes.iterator(); iterator.hasNext(); ) {
            Node childNode = iterator.next();

            if (!findNearestPageOfNode(childNode).getPath().equalsIgnoreCase(pageNode.getPath())) {
                iterator.remove();
            }
        }
    }
}
