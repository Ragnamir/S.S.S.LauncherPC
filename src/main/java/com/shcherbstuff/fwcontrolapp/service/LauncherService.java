package com.shcherbstuff.fwcontrolapp.service;

import com.shcherbstuff.fwcontrolapp.domain.Launcher;
import com.shcherbstuff.fwcontrolapp.repository.LauncherRepository;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class LauncherService {

    private final LauncherRepository launcherRepository;

    public LauncherService(LauncherRepository launcherRepository) {
        this.launcherRepository = launcherRepository;
    }

    public List<Launcher> findAll() {
        return launcherRepository.findAll();
    }

    public Launcher getById(Long id) {
        return launcherRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Пускалка не найдена: " + id));
    }

    public Launcher create(Launcher launcher) {
        return launcherRepository.save(launcher);
    }

    public Launcher update(Long id, Launcher payload) {
        Launcher existing = getById(id);
        existing.setName(payload.getName());
        existing.setDescription(payload.getDescription());
        existing.setBankDepth(payload.getBankDepth());
        existing.setRfChannel(payload.getRfChannel());
        existing.setTxAddress(payload.getTxAddress());
        existing.setRxAddress(payload.getRxAddress());
        existing.setCryptKey1(payload.getCryptKey1());
        existing.setCryptKey2(payload.getCryptKey2());
        existing.setNotes(payload.getNotes());
        return launcherRepository.save(existing);
    }

    public void delete(Long id) {
        launcherRepository.deleteById(id);
    }
}


