/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.identity.domain.service;

import com.imputar.identity.domain.model.HierarchyLink;
import com.imputar.identity.domain.repository.HierarchyLinkRepository;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class HierarchyVisibilityService {

  private final HierarchyLinkRepository hierarchyLinkRepository;

  /**
   * Devuelve todos los IDs de subordinados directos e indirectos de un usuario usando BFS sobre el
   * grafo de jerarquía. Fetches all links in one query to avoid N+1.
   */
  public Set<UUID> getAllSubordinateIds(UUID userId) {
    List<HierarchyLink> allLinks = hierarchyLinkRepository.findAllWithUsers();

    Map<UUID, Set<UUID>> adjacency = new HashMap<>();
    for (HierarchyLink link : allLinks) {
      adjacency
          .computeIfAbsent(link.getSuperior().getId(), k -> new HashSet<>())
          .add(link.getSubordinate().getId());
    }

    Set<UUID> visited = new HashSet<>();
    Queue<UUID> queue = new LinkedList<>();
    queue.add(userId);

    while (!queue.isEmpty()) {
      UUID current = queue.poll();
      if (visited.contains(current)) continue;
      visited.add(current);

      Set<UUID> subs = adjacency.getOrDefault(current, Set.of());
      for (UUID subId : subs) {
        if (!visited.contains(subId)) {
          queue.add(subId);
        }
      }
    }
    visited.remove(userId);
    return visited;
  }

  /**
   * Comprueba si userId puede ver las entradas de targetUserId (es superior directo o indirecto, o
   * es admin).
   */
  public boolean canViewUser(UUID viewerId, UUID targetUserId) {
    if (viewerId.equals(targetUserId)) return true;
    return getAllSubordinateIds(viewerId).contains(targetUserId);
  }

  /** Devuelve todos los IDs visibles para un usuario (él mismo + subordinados). */
  public Set<UUID> getVisibleUserIds(UUID userId) {
    Set<UUID> ids = new HashSet<>(getAllSubordinateIds(userId));
    ids.add(userId);
    return ids;
  }

  /** Indica si un usuario tiene subordinados (es líder de equipo). */
  public boolean hasSubordinates(UUID userId) {
    return !hierarchyLinkRepository.findSubordinatesOf(userId).isEmpty();
  }
}
