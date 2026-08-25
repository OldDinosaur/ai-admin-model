package com.example.sys.module.ai.tool;

/**
 * 工具产出的可下载附件（文本类，如 CSV）。
 * <p>由 {@link AiTool#attachment(java.util.Map, ToolContext, Object)} 返回，编排层在工具
 * <b>鉴权并执行成功后</b>据此向前端下发 download 事件，用户点击才保存到本地。
 *
 * @param filename 建议的下载文件名（如 {@code notices.csv}）
 * @param mimeType MIME 类型（如 {@code text/csv;charset=UTF-8}）
 * @param content  文件文本内容（如需被 Excel 正确识别 UTF-8，应自带 BOM 前缀）
 */
public record ToolAttachment(String filename, String mimeType, String content) {
}
