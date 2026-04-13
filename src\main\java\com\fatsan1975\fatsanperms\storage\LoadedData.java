package com.fatsan1975.fatsanperms.storage;

import com.fatsan1975.fatsanperms.domain.GroupRecord;
import com.fatsan1975.fatsanperms.domain.UserRecord;
import java.util.Map;
import java.util.UUID;

public record LoadedData(Map<String, GroupRecord> groups, Map<UUID, UserRecord> users) {}
