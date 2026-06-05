package org.ruoyi.novelscript.controller;

import lombok.RequiredArgsConstructor;
import org.ruoyi.novelscript.domain.NovelCharacter;
import org.ruoyi.novelscript.mapper.CharacterMapper;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/novel-script/character")
@RequiredArgsConstructor
public class CharacterController {

    private final CharacterMapper characterMapper;

    @GetMapping("/list/{projectId}")
    public List<NovelCharacter> list(@PathVariable Long projectId) {
        return characterMapper.selectByProjectId(projectId);
    }
}
