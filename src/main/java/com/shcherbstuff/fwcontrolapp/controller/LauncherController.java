package com.shcherbstuff.fwcontrolapp.controller;

import com.shcherbstuff.fwcontrolapp.domain.Launcher;
import com.shcherbstuff.fwcontrolapp.dto.ByteArrayUtils;
import com.shcherbstuff.fwcontrolapp.dto.LauncherRequest;
import com.shcherbstuff.fwcontrolapp.dto.LauncherResponse;
import com.shcherbstuff.fwcontrolapp.service.LauncherService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/launchers")
@Validated
public class LauncherController {

    private final LauncherService launcherService;

    public LauncherController(LauncherService launcherService) {
        this.launcherService = launcherService;
    }

    @GetMapping
    public List<LauncherResponse> getLaunchers() {
        return launcherService.findAll().stream()
                .map(LauncherController::toResponse)
                .toList();
    }

    @GetMapping("/{id}")
    public LauncherResponse getLauncher(@PathVariable Long id) {
        return toResponse(launcherService.getById(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public LauncherResponse createLauncher(@Valid @RequestBody LauncherRequest request) {
        Launcher launcher = fromRequest(request);
        return toResponse(launcherService.create(launcher));
    }

    @PutMapping("/{id}")
    public LauncherResponse updateLauncher(@PathVariable Long id,
                                           @Valid @RequestBody LauncherRequest request) {
        Launcher launcher = fromRequest(request);
        return toResponse(launcherService.update(id, launcher));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteLauncher(@PathVariable Long id) {
        launcherService.delete(id);
    }

    private static Launcher fromRequest(LauncherRequest request) {
        Launcher launcher = new Launcher();
        launcher.setName(request.getName());
        launcher.setDescription(request.getDescription());
        launcher.setBankDepth(request.getBankDepth());
        launcher.setRfChannel(request.getRfChannel());
        launcher.setTxAddress(ByteArrayUtils.fromIntList(request.getTxAddress(), 5));
        launcher.setRxAddress(ByteArrayUtils.fromIntList(request.getRxAddress(), 5));
        launcher.setCryptKey1(ByteArrayUtils.fromIntList(request.getCryptKey1(), 4));
        launcher.setCryptKey2(ByteArrayUtils.fromIntList(request.getCryptKey2(), 4));
        launcher.setNotes(request.getNotes());
        return launcher;
    }

    private static LauncherResponse toResponse(Launcher launcher) {
        return new LauncherResponse(
                launcher.getId(),
                launcher.getName(),
                launcher.getDescription(),
                launcher.getBankDepth(),
                launcher.getRfChannel(),
                ByteArrayUtils.toIntList(launcher.getTxAddress()),
                ByteArrayUtils.toIntList(launcher.getRxAddress()),
                ByteArrayUtils.toIntList(launcher.getCryptKey1()),
                ByteArrayUtils.toIntList(launcher.getCryptKey2()),
                launcher.getNotes()
        );
    }
}


