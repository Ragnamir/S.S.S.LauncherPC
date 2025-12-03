package com.shcherbstuff.fwcontrolapp.repository;

import com.shcherbstuff.fwcontrolapp.domain.Launcher;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface LauncherRepository extends JpaRepository<Launcher, Long> {
    Optional<Launcher> findByNameIgnoreCase(String name);
}







