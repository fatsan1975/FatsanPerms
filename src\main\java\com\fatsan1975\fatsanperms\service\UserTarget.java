package com.fatsan1975.fatsanperms.service;

import com.fatsan1975.fatsanperms.domain.UserRecord;
import java.util.UUID;

public record UserTarget(UUID uuid, String displayName, UserRecord userRecord) {}
