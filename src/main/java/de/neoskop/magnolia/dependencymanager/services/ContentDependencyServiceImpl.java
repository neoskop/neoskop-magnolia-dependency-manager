package de.neoskop.magnolia.dependencymanager.services;

import com.google.common.collect.Maps;
import com.google.common.collect.Sets;
import de.neoskop.magnolia.dependencymanager.util.NodeHolder;
import info.magnolia.cms.util.QueryUtil;
import info.magnolia.dam.jcr.DamConstants;
import info.magnolia.jcr.util.NodeTypes;
import info.magnolia.repository.RepositoryConstants;
import info.magnolia.ui.vaadin.integration.contentconnector.ContentConnector;
import info.magnolia.ui.vaadin.integration.contentconnector.JcrContentConnector;

import javax.inject.Inject;
import javax.jcr.*;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ContentDependencyServiceImpl implements ContentDependencyService {
	private final JcrContentConnector contentConnector;

	@Inject
	public ContentDependencyServiceImpl(ContentConnector contentConnector) {
		this.contentConnector = (JcrContentConnector) contentConnector;
	}

	public Map<NodeHolder, Set<Node>> retrieveDependentResourcesOfPage(String nodePath, boolean includeSubpages)
			throws RepositoryException {
		Node node = retrieveNodeFromPath(nodePath);
		Set<Node> childNodes = retrieveAllDescendants(node);

		if (!includeSubpages) {
			pruneSubpages(node, childNodes);
		}

		return findDependendantResources(childNodes);
	}

	public Set<NodeHolder> retrieveDependentResourcesOfAsset(String nodePath) throws RepositoryException {
		Node node = retrieveNodeFromPath(nodePath);
		return retrieveDependentPages(node);
	}

	private Node retrieveNodeFromPath(String pageNodePath) throws RepositoryException {
		Object itemId = contentConnector.getItemIdByUrlFragment(pageNodePath);
		return (Node) contentConnector.getItem(itemId).getJcrItem();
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
