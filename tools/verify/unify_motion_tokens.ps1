# Unifies the ClickGUI's hover and press animation rates onto the shared motion tokens.
#
# WHY this is a script and not per-site edits: the rates were 14 / 16 / 18 for hover and 30 for press,
# spread over ~25 call sites. Unifying them one at a time is how a couple get missed, and a hover rate
# that disagrees with its neighbours is exactly the "controls settle at different moments" defect the
# shared tokens exist to remove.
#
# The replacements are literal (no regex) on purpose: every one of them is an exact line of the file,
# so a mistyped pattern fails loudly as "0 replaced" instead of silently mangling a call site.
#
# Run from the OpenAugustus directory:  & .\tools\verify\unify_motion_tokens.ps1 [-WhatIf]

param([switch]$WhatIf)

$ErrorActionPreference = 'Stop'
$file = Join-Path (Split-Path -Parent (Split-Path -Parent $PSScriptRoot)) 'src\main\java\net\augustus\clickgui\MainClickGuiWindow.java'
if (-not (Test-Path $file)) { Write-Host "not found: $file" -ForegroundColor Red; exit 2 }

$text = [System.IO.File]::ReadAllText($file, [System.Text.Encoding]::UTF8)
$original = $text

# Each entry: exact source text -> exact replacement. Hover states move to the shared 16 rate via
# smoothStateAt; press detents move to the shared press rates via smoothPress.
$edits = @(
    @('UiAnimation.smoothState("profile_card_hov", cardHover ? 1.0F : 0.0F, 14.0F)',
      'UiTheme.smoothStateAt("profile_card_hov", cardHover ? 1.0F : 0.0F, 16.0F)'),
    @('UiAnimation.smoothState("hdr_back_hov", backHover ? 1.0F : 0.0F, 16.0F)',
      'UiTheme.smoothStateAt("hdr_back_hov", backHover ? 1.0F : 0.0F, 16.0F)'),
    @('UiAnimation.smoothState("hdr_fwd_hov", fwdHover ? 1.0F : 0.0F, 16.0F)',
      'UiTheme.smoothStateAt("hdr_fwd_hov", fwdHover ? 1.0F : 0.0F, 16.0F)'),
    @('UiAnimation.smoothState("win_close_hov", closeHover ? 1.0F : 0.0F, 18.0F)',
      'UiTheme.smoothStateAt("win_close_hov", closeHover ? 1.0F : 0.0F, 16.0F)'),
    @('UiAnimation.smoothState("win_max_hov", maxHover ? 1.0F : 0.0F, 18.0F)',
      'UiTheme.smoothStateAt("win_max_hov", maxHover ? 1.0F : 0.0F, 16.0F)'),
    @('UiAnimation.smoothState("win_min_hov", minHover ? 1.0F : 0.0F, 18.0F)',
      'UiTheme.smoothStateAt("win_min_hov", minHover ? 1.0F : 0.0F, 16.0F)'),
    @('UiAnimation.smoothState("hdr_status_act", enabled ? 1.0F : 0.0F, 18.0F)',
      'UiTheme.smoothStateAt("hdr_status_act", enabled ? 1.0F : 0.0F, 16.0F)'),
    @('UiAnimation.smoothState("hdr_status_hov", toggleHover ? 1.0F : 0.0F, 18.0F)',
      'UiTheme.smoothStateAt("hdr_status_hov", toggleHover ? 1.0F : 0.0F, 16.0F)'),
    @('UiAnimation.smoothState("mod_view_act_hov", actHov ? 1.0F : 0.0F, 16.0F)',
      'UiTheme.smoothStateAt("mod_view_act_hov", actHov ? 1.0F : 0.0F, 16.0F)'),
    @('UiAnimation.smoothState("mod_view_hov_" + i, hovered ? 1.0F : 0.0F, 16.0F)',
      'UiTheme.smoothStateAt("mod_view_hov_" + i, hovered ? 1.0F : 0.0F, 16.0F)'),
    @('UiAnimation.smoothState("mod_view_act_" + i, active ? 1.0F : 0.0F, 18.0F)',
      'UiTheme.smoothStateAt("mod_view_act_" + i, active ? 1.0F : 0.0F, 16.0F)'),
    @('UiAnimation.smoothState("row_gear_" + module.getName(), gearHover ? 1.0F : 0.0F, 18.0F)',
      'UiTheme.smoothStateAt("row_gear_" + module.getName(), gearHover ? 1.0F : 0.0F, 16.0F)'),
    @('UiAnimation.smoothState("grid_gear_" + module.getName(), gearHover ? 1.0F : 0.0F, 18.0F)',
      'UiTheme.smoothStateAt("grid_gear_" + module.getName(), gearHover ? 1.0F : 0.0F, 16.0F)'),
    @('UiAnimation.smoothState("cfg_sel_" + item.getConfigName(), selected ? 1.0F : 0.0F, 16.0F)',
      'UiTheme.smoothStateAt("cfg_sel_" + item.getConfigName(), selected ? 1.0F : 0.0F, 16.0F)'),
    @('UiAnimation.smoothState("cfg_hov_" + item.getConfigName(), hovered ? 1.0F : 0.0F, 16.0F)',
      'UiTheme.smoothStateAt("cfg_hov_" + item.getConfigName(), hovered ? 1.0F : 0.0F, 16.0F)'),
    @('UiAnimation.smoothState("ctx_hov_" + text, hovered ? 1.0F : 0.0F, 18.0F)',
      'UiTheme.smoothStateAt("ctx_hov_" + text, hovered ? 1.0F : 0.0F, 16.0F)'),
    @('UiAnimation.smoothState("rail_grp_hov_" + group, hovered ? 1.0F : 0.0F, 16.0F)',
      'UiTheme.smoothStateAt("rail_grp_hov_" + group, hovered ? 1.0F : 0.0F, 16.0F)'),
    @('UiAnimation.smoothState("rail_collapse_hov", hovered ? 1.0F : 0.0F, 16.0F)',
      'UiTheme.smoothStateAt("rail_collapse_hov", hovered ? 1.0F : 0.0F, 16.0F)'),

    @('UiAnimation.smoothState("hdr_back_prs", backHover && UiAnimation.isPrimaryMouseDown() ? 1.0F : 0.0F, 30.0F)',
      'UiTheme.smoothPress("hdr_back_prs", 0.0F, backHover && UiAnimation.isPrimaryMouseDown())'),
    @('UiAnimation.smoothState("hdr_fwd_prs", fwdHover && UiAnimation.isPrimaryMouseDown() ? 1.0F : 0.0F, 30.0F)',
      'UiTheme.smoothPress("hdr_fwd_prs", 0.0F, fwdHover && UiAnimation.isPrimaryMouseDown())'),
    @('UiAnimation.smoothState("win_close_prs", closeHover && UiAnimation.isPrimaryMouseDown() ? 1.0F : 0.0F, 30.0F)',
      'UiTheme.smoothPress("win_close_prs", 0.0F, closeHover && UiAnimation.isPrimaryMouseDown())'),
    @('UiAnimation.smoothState("win_max_prs", maxHover && UiAnimation.isPrimaryMouseDown() ? 1.0F : 0.0F, 30.0F)',
      'UiTheme.smoothPress("win_max_prs", 0.0F, maxHover && UiAnimation.isPrimaryMouseDown())'),
    @('UiAnimation.smoothState("win_min_prs", minHover && UiAnimation.isPrimaryMouseDown() ? 1.0F : 0.0F, 30.0F)',
      'UiTheme.smoothPress("win_min_prs", 0.0F, minHover && UiAnimation.isPrimaryMouseDown())'),
    @('UiAnimation.smoothState("mod_view_act_prs", actHov && UiAnimation.isPrimaryMouseDown() ? 1.0F : 0.0F, 30.0F)',
      'UiTheme.smoothPress("mod_view_act_prs", 0.0F, actHov && UiAnimation.isPrimaryMouseDown())'),
    @('UiAnimation.smoothState("mod_view_prs_" + i, pressed ? 1.0F : 0.0F, 30.0F)',
      'UiTheme.smoothPress("mod_view_prs_" + i, 0.0F, pressed)'),
    @('UiAnimation.smoothState("ctx_prs_" + text, pressed ? 1.0F : 0.0F, 30.0F)',
      'UiTheme.smoothPress("ctx_prs_" + text, 0.0F, pressed)')
)

$converted = 0
$missing = @()
foreach ($e in $edits) {
    if ($text.Contains($e[0])) {
        $text = $text.Replace($e[0], $e[1])
        $converted++
    } else {
        $missing += $e[0]
    }
}

Write-Host "call sites unified : $converted of $($edits.Count)"
if ($missing.Count -gt 0) {
    Write-Host "NOT FOUND (the source moved on; update this list):" -ForegroundColor Yellow
    foreach ($m in $missing) { Write-Host "  $m" -ForegroundColor Yellow }
}
$remaining = ([regex]::Matches($text, 'UiAnimation\.smoothState\("').Count)
Write-Host "remaining keyed UiAnimation.smoothState calls (slide/group animations keep their own rate): $remaining"

if ($converted -eq 0) { Write-Host 'no change' -ForegroundColor Yellow; exit 1 }
if ($WhatIf) { Write-Host 'WhatIf: not written' -ForegroundColor Yellow; exit 0 }

[System.IO.File]::WriteAllText($file, $text, (New-Object System.Text.UTF8Encoding($false)))
Write-Host 'written' -ForegroundColor Green
