package com.imputar.identity.domain.service;

import com.imputar.identity.domain.repository.HierarchyLinkRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
@RequiredArgsConstructor
public class HierarchyVisibilityService {

    private final HierarchyLinkRepository hierarchyLinkRepository;

    /**
     * Devuelve todos los IDs de subordinados directos e indirectos de un usuario
     * usando BFS sobre el grafo de jerarquía.
     */
    public Set<UUID> getAllSubordinateIds(UUID userId) {
        Set<UUID> visited = new HashSet<>();
        Queue<UUID> queue = new LinkedList<>();
        queue.add(userId);

        while (!queue.isEmpty()) {
            UUID current = queue.poll();
            if (visited.contains(current)) continue;
            visited.add(current);

            hierarchyLinkRepository.findSubordinatesOf(current).forEach(link -> {
                UUID subId = link.getSubordinate().getId();
                if (!visited.contains(subId)) {
                    queue.add(subId);
                }
            });
        }
        visited.remove(userId); // excluir al propio usuario
        return visited;
    }

    /**
     * Comprueba si userId puede ver las entradas de targetUserId
     * (es superior directo o indirecto, o es admin).
     */
    public boolean canViewUser(UUID viewerId, UUID targetUserId) {
        if (viewerId.equals(targetUserId)) return true;
        return getAllSubordinateIds(viewerId).contains(targetUserId);
    }

    /**
     * Devuelve todos los IDs visibles para un usuario (él mismo + subordinados).
     */
    public Set<UUID> getVisibleUserIds(UUID userId) {
        Set<UUID> ids = getAllSubordinateIds(userId);
        ids.add(userId);
        return ids;
    }

    /**
     * Indica si un usuario tiene subordinados (es líder de equipo).
     */
    public boolean hasSubordinates(UUID userId) {
        return !hierarchyLinkRepository.findSubordinatesOf(userId).isEmpty();
    }
}

