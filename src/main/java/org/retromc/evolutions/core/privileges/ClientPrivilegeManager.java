package org.retromc.evolutions.core.privileges;

import org.retromc.evolutions.core.events.v1.ClientPrivilegesEvent;

import java.util.EnumMap;
import java.util.Map;

public class ClientPrivilegeManager {
    private final EnumMap<ClientPrivilege, Boolean> states =
            new EnumMap<>(ClientPrivilege.class);

    public ClientPrivilegeManager() {
        resetToDefaults();
    }

    public ClientPrivilegeManager(Map<ClientPrivilege, Boolean> initialStates) {
        resetToDefaults();
        setAll(initialStates);
    }

    public void set(ClientPrivilege priv, boolean value) {
        states.put(priv, value);
    }

    public boolean isEnabled(ClientPrivilege priv) {
        return states.getOrDefault(priv, false);
    }

    public void resetToDefaults() {
        states.clear();
        for (ClientPrivilege p : ClientPrivilege.values()) {
            states.put(p, p.isDefaultEnabled());
        }
    }

    public void setAll(Map<ClientPrivilege, Boolean> newStates) {
        if (newStates == null) return;
        for (Map.Entry<ClientPrivilege, Boolean> entry : newStates.entrySet()) {
            if (entry.getKey() != null && entry.getValue() != null) {
                states.put(entry.getKey(), entry.getValue());
            }
        }
    }

    public Map<ClientPrivilege, Boolean> getAll() {
        return new EnumMap<>(states);
    }

    public void applyEvent(ClientPrivilegesEvent event) {
        if (event == null) return;
        setAll(event.getPrivileges());
    }

    public ClientPrivilegesEvent toEvent() {
        return new ClientPrivilegesEvent(getAll());
    }
}
