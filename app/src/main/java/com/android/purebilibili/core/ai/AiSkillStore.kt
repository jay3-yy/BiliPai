package com.android.purebilibili.core.ai

import android.app.Application
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.android.purebilibili.core.store.AccountSessionIdentity
import com.android.purebilibili.core.store.TokenManager
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.SetSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

private object AiSkillStorage {
    @Volatile
    private var instance: DataStore<Preferences>? = null

    fun get(app: Application): DataStore<Preferences> = instance ?: synchronized(this) {
        instance ?: PreferenceDataStoreFactory.create {
            File(app.noBackupFilesDir, "bilipai_ai_skills.preferences_pb")
        }.also { instance = it }
    }
}

internal class AiSkillStore(private val identity: AccountSessionIdentity) {
    private val scope = identity.mid?.toString() ?: "guest"
    private val customSkillsKey = stringPreferencesKey("custom_skills_$scope")
    private val disabledBuiltinIdsKey = stringPreferencesKey("disabled_builtins_$scope")

    private fun checkSession() {
        if (TokenManager.accountIdentity.value != identity) throw CancellationException()
    }

    companion object {
        private val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

        fun skillsFlow(context: Application): Flow<List<AiSkill>> = combine(
            TokenManager.accountIdentity,
            AiSkillStorage.get(context).data,
        ) { identity, prefs ->
            AiSkillStore(identity).readMergedSkills(prefs)
        }.distinctUntilChanged().flowOn(Dispatchers.IO)
    }

    private fun readCustomSkills(prefs: Preferences): List<AiSkill> {
        val raw = prefs[customSkillsKey].orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            json.decodeFromString(ListSerializer(AiSkill.serializer()), raw)
                .map { it.copy(isBuiltin = false) }
        }.getOrDefault(emptyList())
    }

    private fun readDisabledBuiltins(prefs: Preferences): Set<String> {
        val raw = prefs[disabledBuiltinIdsKey].orEmpty()
        if (raw.isBlank()) return emptySet()
        return runCatching {
            json.decodeFromString(SetSerializer(String.serializer()), raw)
        }.getOrDefault(emptySet())
    }

    private fun readMergedSkills(prefs: Preferences): List<AiSkill> {
        val disabledBuiltins = readDisabledBuiltins(prefs)
        val builtins = BUILTIN_AI_SKILLS.map { skill ->
            skill.copy(enabled = skill.id !in disabledBuiltins)
        }
        val customs = readCustomSkills(prefs)
        return builtins + customs
    }

    suspend fun toggleSkill(context: Application, skillId: String, enabled: Boolean) = withContext(Dispatchers.IO) {
        checkSession()
        val isBuiltin = BUILTIN_AI_SKILLS.any { it.id == skillId }
        AiSkillStorage.get(context).edit { prefs ->
            checkSession()
            if (isBuiltin) {
                val nextDisabled = readDisabledBuiltins(prefs).toMutableSet()
                if (enabled) nextDisabled.remove(skillId) else nextDisabled.add(skillId)
                prefs[disabledBuiltinIdsKey] = json.encodeToString(SetSerializer(String.serializer()), nextDisabled)
            } else {
                val updated = readCustomSkills(prefs).map { skill ->
                    if (skill.id == skillId) skill.copy(enabled = enabled) else skill
                }
                prefs[customSkillsKey] = json.encodeToString(ListSerializer(AiSkill.serializer()), updated)
            }
        }
    }

    suspend fun saveCustomSkill(context: Application, skill: AiSkill): AiSkill = withContext(Dispatchers.IO) {
        val cleanName = skill.name.trim().take(48)
        val cleanDesc = skill.description.trim().take(140).ifBlank { "自定义 Skill：$cleanName" }
        val cleanInstr = skill.instructions.trim().take(MAX_AI_SKILL_INSTRUCTIONS_CHARS)
        require(cleanName.isNotEmpty() && cleanInstr.isNotEmpty()) { "Skill 名称和指引内容不能为空" }
        require(!containsSensitiveAiSecret(cleanName, cleanDesc, cleanInstr)) {
            "Skill 内容不得包含 API Key、Cookie 或登录凭据"
        }
        val cleanId = sanitizeSkillId(skill.id.ifBlank { "custom-$cleanName" })
        require(BUILTIN_AI_SKILLS.none { it.id == cleanId }) { "自定义 Skill ID 不能与内置 Skill 重名" }
        val normalized = skill.copy(
            id = cleanId,
            name = cleanName,
            description = cleanDesc,
            instructions = cleanInstr,
            isBuiltin = false,
        )
        checkSession()
        AiSkillStorage.get(context).edit { prefs ->
            checkSession()
            val list = readCustomSkills(prefs).toMutableList()
            val existingIdx = list.indexOfFirst { it.id == normalized.id }
            if (existingIdx >= 0) {
                list[existingIdx] = normalized
            } else {
                require(list.size < MAX_CUSTOM_AI_SKILLS) { "最多保存 $MAX_CUSTOM_AI_SKILLS 个自定义 Skill" }
                list += normalized
            }
            prefs[customSkillsKey] = json.encodeToString(ListSerializer(AiSkill.serializer()), list)
        }
        normalized
    }

    suspend fun importSkillMarkdown(context: Application, rawMarkdown: String): AiSkill {
        val parsed = parseSkillMarkdown(rawMarkdown)
            ?: throw IllegalArgumentException("无法解析 SKILL.md，请确认包含名称与正文且不含敏感凭据。")
        return saveCustomSkill(context, parsed)
    }

    suspend fun deleteCustomSkill(context: Application, skillId: String) = withContext(Dispatchers.IO) {
        checkSession()
        AiSkillStorage.get(context).edit { prefs ->
            checkSession()
            val next = readCustomSkills(prefs).filterNot { it.id == skillId }
            prefs[customSkillsKey] = json.encodeToString(ListSerializer(AiSkill.serializer()), next)
        }
    }
}
