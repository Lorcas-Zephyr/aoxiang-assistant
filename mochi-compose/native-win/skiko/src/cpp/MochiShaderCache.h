// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

#pragma once

#include <windows.h>
#include <cstdint>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <filesystem>
#include <string>
#include <SkData.h>
#include <ganesh/GrContextOptions.h>

/**
 * Keeps compiled GPU programs on disk, so an effect only stutters the very first time it is ever shown.
 *
 * Files live in %LOCALAPPDATA%\<program name>\ShaderCache. They can be deleted at any time: a missing or
 * rejected program is compiled again. Nothing is written when that folder cannot be created.
 */
class MochiShaderCache : public GrContextOptions::PersistentCache {
public:
    static MochiShaderCache* Get() {
        static MochiShaderCache cache;
        return &cache;
    }

    sk_sp<SkData> load(const SkData& key) override {
        if (directory.empty()) return nullptr;
        sk_sp<SkData> file = read(fileFor(key));
        const size_t header = sizeof(uint32_t) + key.size();
        if (!file || file->size() <= header) return nullptr;
        uint32_t keySize = 0;
        std::memcpy(&keySize, file->data(), sizeof(keySize));
        // Guards against two keys sharing a file name.
        if (keySize != key.size() || std::memcmp(file->bytes() + sizeof(keySize), key.data(), keySize) != 0) return nullptr;
        return SkData::MakeWithCopy(file->bytes() + header, file->size() - header);
    }

    void store(const SkData& key, const SkData& data) override {
        if (directory.empty()) return;
        const std::filesystem::path target = fileFor(key);
        std::filesystem::path partial = target;
        partial += L".part";
        FILE* out = _wfopen(partial.c_str(), L"wb");
        if (!out) return;
        const uint32_t keySize = static_cast<uint32_t>(key.size());
        const bool written = std::fwrite(&keySize, sizeof(keySize), 1, out) == 1 &&
                             std::fwrite(key.data(), key.size(), 1, out) == 1 &&
                             std::fwrite(data.data(), data.size(), 1, out) == 1;
        std::fclose(out);
        std::error_code error;
        if (written) {
            std::filesystem::rename(partial, target, error);
        } else {
            std::filesystem::remove(partial, error);
        }
    }

private:
    MochiShaderCache() {
        const wchar_t* local = _wgetenv(L"LOCALAPPDATA");
        wchar_t program[MAX_PATH] = {};
        const DWORD length = GetModuleFileNameW(nullptr, program, MAX_PATH);
        if (!local || length == 0 || length == MAX_PATH) return;
        const std::filesystem::path folder = std::filesystem::path(local) / std::filesystem::path(program).stem() / L"ShaderCache";
        std::error_code error;
        std::filesystem::create_directories(folder, error);
        if (error) return;
        discardWhenLarge(folder);
        directory = folder;
    }

    /** Driver updates leave unused programs behind. */
    static void discardWhenLarge(const std::filesystem::path& folder) {
        std::error_code error;
        uintmax_t total = 0;
        for (const auto& entry : std::filesystem::directory_iterator(folder, error)) {
            const uintmax_t size = entry.file_size(error);
            if (!error) total += size;
        }
        if (total < kMaxBytes) return;
        for (const auto& entry : std::filesystem::directory_iterator(folder, error)) {
            if (entry.path().extension() == L".program") std::filesystem::remove(entry.path(), error);
        }
    }

    static sk_sp<SkData> read(const std::filesystem::path& path) {
        FILE* in = _wfopen(path.c_str(), L"rb");
        if (!in) return nullptr;
        std::fseek(in, 0, SEEK_END);
        const long size = std::ftell(in);
        std::rewind(in);
        sk_sp<SkData> data;
        if (size > 0) {
            data = SkData::MakeUninitialized(static_cast<size_t>(size));
            if (std::fread(data->writable_data(), static_cast<size_t>(size), 1, in) != 1) data = nullptr;
        }
        std::fclose(in);
        return data;
    }

    std::filesystem::path fileFor(const SkData& key) const {
        uint64_t hash = 14695981039346656037ull;  // FNV-1a
        for (size_t i = 0; i < key.size(); i++) hash = (hash ^ key.bytes()[i]) * 1099511628211ull;
        wchar_t name[32];
        std::swprintf(name, 32, L"%016llx.program", static_cast<unsigned long long>(hash));
        return directory / name;
    }

    static constexpr uintmax_t kMaxBytes = 48u * 1024 * 1024;

    std::filesystem::path directory;
};
