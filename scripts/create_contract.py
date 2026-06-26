#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
培训服务合同Word文档生成脚本
使用python-docx库生成符合中文合同规范的Word文档
"""
import os
import sys
from docx import Document
from docx.shared import Pt, Cm, RGBColor, Inches
from docx.enum.text import WD_ALIGN_PARAGRAPH, WD_LINE_SPACING
from docx.enum.table import WD_TABLE_ALIGNMENT, WD_CELL_VERTICAL_ALIGNMENT
from docx.oxml.ns import qn
from docx.oxml import OxmlElement


def set_cell_border(cell, **kwargs):
    """设置单元格边框"""
    tc = cell._tc
    tcPr = tc.get_or_add_tcPr()
    tcBorders = OxmlElement('w:tcBorders')
    for edge in ('top', 'left', 'bottom', 'right'):
        if edge in kwargs:
            edge_data = kwargs[edge]
            tag = 'w:{}'.format(edge)
            element = OxmlElement(tag)
            for key, value in edge_data.items():
                element.set(qn('w:{}'.format(key)), value)
            tcBorders.append(element)
    tcPr.append(tcBorders)


def set_run_font(run, font_name='宋体', font_size=12, bold=False):
    """设置run的字体格式"""
    run.font.name = font_name
    run.font.size = Pt(font_size)
    run.font.bold = bold
    run._element.rPr.rFonts.set(qn('w:eastAsia'), font_name)


def add_title_paragraph(doc, text, font_size=22, bold=True, alignment=WD_ALIGN_PARAGRAPH.CENTER, space_before=0, space_after=20):
    """添加标题段落"""
    p = doc.add_paragraph()
    p.alignment = alignment
    p.paragraph_format.space_before = Pt(space_before)
    p.paragraph_format.space_after = Pt(space_after)
    run = p.add_run(text)
    set_run_font(run, '黑体', font_size, bold)
    return p


def add_heading_paragraph(doc, text, font_size=14, bold=True, alignment=WD_ALIGN_PARAGRAPH.LEFT, space_before=12, space_after=6):
    """添加章节标题段落"""
    p = doc.add_paragraph()
    p.alignment = alignment
    p.paragraph_format.space_before = Pt(space_before)
    p.paragraph_format.space_after = Pt(space_after)
    run = p.add_run(text)
    set_run_font(run, '黑体', font_size, bold)
    return p


def add_body_paragraph(doc, text, font_size=12, alignment=WD_ALIGN_PARAGRAPH.JUSTIFY, space_before=0, space_after=6, first_line_indent=24, bold=False):
    """添加正文段落"""
    p = doc.add_paragraph()
    p.alignment = alignment
    p.paragraph_format.space_before = Pt(space_before)
    p.paragraph_format.space_after = Pt(space_after)
    p.paragraph_format.first_line_indent = Pt(first_line_indent)
    run = p.add_run(text)
    set_run_font(run, '仿宋', font_size, bold)
    return p


def add_run_to_paragraph(paragraph, text, font_name='仿宋', font_size=12, bold=False):
    """向段落中添加run"""
    run = paragraph.add_run(text)
    set_run_font(run, font_name, font_size, bold)
    return run


def create_contract():
    """创建培训服务合同文档"""
    doc = Document()

    # 设置页面边距
    sections = doc.sections
    for section in sections:
        section.top_margin = Cm(2.54)
        section.bottom_margin = Cm(2.54)
        section.left_margin = Cm(3.17)
        section.right_margin = Cm(2.54)

    # ===== 合同标题 =====
    add_title_paragraph(doc, '培训服务合同', font_size=22, bold=True, space_after=10)
    add_title_paragraph(doc, '（修订版）', font_size=16, bold=False, space_after=20)

    # ===== 合同编号 =====
    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.RIGHT
    p.paragraph_format.space_after = Pt(12)
    run = p.add_run('合同编号：202604PX01')
    set_run_font(run, '仿宋', 12, False)

    # ===== 甲乙双方信息 =====
    add_heading_paragraph(doc, '甲方（委托方）：', font_size=12, bold=True, space_before=6, space_after=3)

    party_a_info = [
        '公司名称：________________________',
        '统一社会信用代码：________________',
        '法定代表人：______________________',
        '注册地址：________________________',
        '联系电话：________________________'
    ]
    for info in party_a_info:
        p = doc.add_paragraph()
        p.alignment = WD_ALIGN_PARAGRAPH.LEFT
        p.paragraph_format.space_before = Pt(0)
        p.paragraph_format.space_after = Pt(3)
        p.paragraph_format.first_line_indent = Pt(0)
        run = p.add_run(info)
        set_run_font(run, '仿宋', 12, False)

    add_heading_paragraph(doc, '乙方（培训方）：', font_size=12, bold=True, space_before=6, space_after=3)

    party_b_info = [
        '公司名称：上海沃睿谷德科技有限公司',
        '统一社会信用代码：91310110MAKBT7FW8C',
        '法定代表人：朱琳',
        '注册地址：上海市杨浦区军工路318号7幢二层',
        '联系电话：13166278741'
    ]
    for info in party_b_info:
        p = doc.add_paragraph()
        p.alignment = WD_ALIGN_PARAGRAPH.LEFT
        p.paragraph_format.space_before = Pt(0)
        p.paragraph_format.space_after = Pt(3)
        p.paragraph_format.first_line_indent = Pt(0)
        run = p.add_run(info)
        set_run_font(run, '仿宋', 12, False)

    # ===== 合同正文引言 =====
    intro_text = '甲乙双方遵循平等自愿、诚实信用原则，依据《中华人民共和国民法典》及相关法律法规，就甲方委托乙方提供企业专项培训服务事宜，订立本合同，以资共同信守。'
    add_body_paragraph(doc, intro_text, space_before=12, first_line_indent=24)

    # ===== 第一条 培训服务内容 =====
    add_heading_paragraph(doc, '第一条 培训服务内容', font_size=14, space_before=12, space_after=6)

    article1_items = [
        ('1.1', '培训主题：大模型编程全栈技能进阶培训'),
        ('1.2', '培训对象：甲方指定在职人员，共计4人'),
        ('1.3', '培训时间：2026年4月26日至2026年5月24日，共计5课时，每课时3小时（理论讲解1小时、实操演练1小时、答疑复盘1小时），总培训时长15小时。'),
        ('1.4', '培训地点：市______区北沙港路60号（详细场地）'),
        ('1.5', '培训形式：线下课程 + 案例演示 + 分组实操 + 课后作业 + 阶段性考核'),
        ('1.6', '课程大纲、交付内容、考核标准详见本合同附件一，附件一与本合同具有同等法律效力。'),
        ('1.7', '乙方如需调整课程顺序、内容或实操案例，应提前3个工作日书面征得甲方同意，不得降低培训标准。')
    ]

    for num, content in article1_items:
        p = doc.add_paragraph()
        p.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY
        p.paragraph_format.space_before = Pt(0)
        p.paragraph_format.space_after = Pt(6)
        p.paragraph_format.first_line_indent = Pt(22)
        run_num = p.add_run(num)
        set_run_font(run_num, '仿宋', 12, False)
        run_content = p.add_run(content)
        set_run_font(run_content, '仿宋', 12, False)

    # ===== 第二条 合同价款及支付方式 =====
    add_heading_paragraph(doc, '第二条 合同价款及支付方式', font_size=14, space_before=12, space_after=6)

    article2_items = [
        ('2.1', '本合同总费用：人民币30000元（大写：叁万元整），含税，开具增值税专用发票，税率1%。'),
        ('2.2', '费用包含：讲师费、课件费、税费、课后答疑服务费，不含参训人员交通、食宿费用。'),
        ('2.3', '付款方式：合同生效后10个工作日内，甲方一次性支付100%费用至乙方对公账户。'),
        ('2.4', '乙方账户信息：\n    开户名：上海沃睿谷德科技有限公司\n    开户行：中国农业银行股份有限公司上海新场支行\n    账  号：09070501040044127'),
        ('2.5', '甲方逾期付款的，每逾期一日按应付金额0.05%支付违约金。'),
        ('2.6', '乙方应在甲方付款后10个工作日内开具并交付合法有效发票。')
    ]

    for num, content in article2_items:
        p = doc.add_paragraph()
        p.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY
        p.paragraph_format.space_before = Pt(0)
        p.paragraph_format.space_after = Pt(6)
        p.paragraph_format.first_line_indent = Pt(22)
        run_num = p.add_run(num)
        set_run_font(run_num, '仿宋', 12, False)
        run_content = p.add_run(content)
        set_run_font(run_content, '仿宋', 12, False)

    # ===== 第三条 甲方义务 =====
    add_heading_paragraph(doc, '第三条 甲方义务', font_size=14, space_before=12, space_after=6)

    article3_items = [
        ('3.1', '甲方按时、足额支付合同费用。'),
        ('3.2', '甲方提前3个工作日向乙方提供参训人员名单，配合乙方完成课前准备。'),
        ('3.3', '甲方变更培训时间、人数、地点的，应提前5个工作日书面通知乙方并协商一致。'),
        ('3.4', '培训期间甲方参训人员的安全、健康、纪律由甲方自行管理与承担责任。'),
        ('3.5', '甲方对乙方商业秘密、课程知识产权承担保密义务，保密期限1年。')
    ]

    for num, content in article3_items:
        p = doc.add_paragraph()
        p.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY
        p.paragraph_format.space_before = Pt(0)
        p.paragraph_format.space_after = Pt(6)
        p.paragraph_format.first_line_indent = Pt(22)
        run_num = p.add_run(num)
        set_run_font(run_num, '仿宋', 12, False)
        run_content = p.add_run(content)
        set_run_font(run_content, '仿宋', 12, False)

    # ===== 第四条 乙方义务 =====
    add_heading_paragraph(doc, '第四条 乙方义务', font_size=14, space_before=12, space_after=6)

    article4_items = [
        ('4.1', '乙方严格按照本合同及附件一约定提供培训服务，保证讲师具备相应专业资质与授课能力，确保课程质量。'),
        ('4.2', '乙方应向甲方提供全套课件、实操源码、模板工具、参考案例等培训资料。'),
        ('4.3', '乙方建立课后答疑渠道，在培训期间及培训结束后15日内为学员提供实操问题解答。'),
        ('4.4', '因乙方原因导致缺课、课时不足、内容与大纲严重不符的，乙方应在15日内安排免费补训。'),
        ('4.5', '因甲方原因（迟到、缺席、不配合、设备/网络问题等）导致培训受影响的，乙方不承担责任。'),
        ('4.6', '培训结束后5个工作日内，乙方向甲方提供培训总结报告。'),
        ('4.7', '乙方对在合作过程中知悉的甲方商业秘密、人员信息承担保密义务，保密期限1年。')
    ]

    for num, content in article4_items:
        p = doc.add_paragraph()
        p.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY
        p.paragraph_format.space_before = Pt(0)
        p.paragraph_format.space_after = Pt(6)
        p.paragraph_format.first_line_indent = Pt(22)
        run_num = p.add_run(num)
        set_run_font(run_num, '仿宋', 12, False)
        run_content = p.add_run(content)
        set_run_font(run_content, '仿宋', 12, False)

    # ===== 第五条 知识产权 =====
    add_heading_paragraph(doc, '第五条 知识产权', font_size=14, space_before=12, space_after=6)

    article5_items = [
        ('5.1', '乙方课程、课件、视频、讲义、案例、源码模板等所有培训资料的知识产权归乙方独家所有。'),
        ('5.2', '甲方仅限本次参训人员内部学习使用，不得转载、复制、售卖、授权第三方使用或用于本合同以外的任何场景。'),
        ('5.3', '甲方违约使用的，应向乙方支付合同总金额2倍违约金；违约金不足以弥补损失的，甲方应另行赔偿。')
    ]

    for num, content in article5_items:
        p = doc.add_paragraph()
        p.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY
        p.paragraph_format.space_before = Pt(0)
        p.paragraph_format.space_after = Pt(6)
        p.paragraph_format.first_line_indent = Pt(22)
        run_num = p.add_run(num)
        set_run_font(run_num, '仿宋', 12, False)
        run_content = p.add_run(content)
        set_run_font(run_content, '仿宋', 12, False)

    # ===== 第六条 验收与确认 =====
    add_heading_paragraph(doc, '第六条 验收与确认', font_size=14, space_before=12, space_after=6)

    article6_items = [
        ('6.1', '培训验收标准：按附件一大纲完成全部授课、课时足额、资料交付齐全、学员签到完整。'),
        ('6.2', '培训结束后，双方签署《培训完成确认单》，作为验收合格凭证。'),
        ('6.3', '甲方应在培训结束后5个工作日内提出书面异议，逾期未提出书面异议或已签署确认单的，视为验收合格。')
    ]

    for num, content in article6_items:
        p = doc.add_paragraph()
        p.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY
        p.paragraph_format.space_before = Pt(0)
        p.paragraph_format.space_after = Pt(6)
        p.paragraph_format.first_line_indent = Pt(22)
        run_num = p.add_run(num)
        set_run_font(run_num, '仿宋', 12, False)
        run_content = p.add_run(content)
        set_run_font(run_content, '仿宋', 12, False)

    # ===== 第七条 违约责任 =====
    add_heading_paragraph(doc, '第七条 违约责任', font_size=14, space_before=12, space_after=6)

    article7_items = [
        ('7.1', '甲方逾期付款、单方取消培训、擅自变更计划、泄密或侵权的，已付款项不予退还，并承担相应违约责任。'),
        ('7.2', '乙方未按约定提供任何培训且无法补训的，应全额退还甲方已支付费用。'),
        ('7.3', '乙方提供的培训存在课时不足、内容严重不符、讲师资质不达标且未按约定补训的，应退还相应课时费用，并按合同总金额10%向甲方支付违约金。'),
        ('7.4', '任何一方违约导致的损失赔偿，以实际损失为限；双方均不承担对方的间接损失、预期利益损失。')
    ]

    for num, content in article7_items:
        p = doc.add_paragraph()
        p.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY
        p.paragraph_format.space_before = Pt(0)
        p.paragraph_format.space_after = Pt(6)
        p.paragraph_format.first_line_indent = Pt(22)
        run_num = p.add_run(num)
        set_run_font(run_num, '仿宋', 12, False)
        run_content = p.add_run(content)
        set_run_font(run_content, '仿宋', 12, False)

    # ===== 第八条 合同解除与终止 =====
    add_heading_paragraph(doc, '第八条 合同解除与终止', font_size=14, space_before=12, space_after=6)

    article8_items = [
        ('8.1', '甲方逾期付款超过15日，乙方有权单方解除合同，已收款项不予退还。'),
        ('8.2', '发生不可抗力（疫情、政策、自然灾害等）的，受阻方应及时通知对方并提供证明，双方协商延期或取消培训；取消培训的，乙方扣除已实际发生成本后退还剩余费用，互不承担违约责任。'),
        ('8.3', '合同义务履行完毕后自动终止。')
    ]

    for num, content in article8_items:
        p = doc.add_paragraph()
        p.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY
        p.paragraph_format.space_before = Pt(0)
        p.paragraph_format.space_after = Pt(6)
        p.paragraph_format.first_line_indent = Pt(22)
        run_num = p.add_run(num)
        set_run_font(run_num, '仿宋', 12, False)
        run_content = p.add_run(content)
        set_run_font(run_content, '仿宋', 12, False)

    # ===== 第九条 争议解决 =====
    add_heading_paragraph(doc, '第九条 争议解决', font_size=14, space_before=12, space_after=6)

    article9_text = '因本合同引起的争议，双方应友好协商解决；协商不成的，任何一方均有权向乙方所在地人民法院提起诉讼。'
    add_body_paragraph(doc, article9_text)

    # ===== 第十条 其他 =====
    add_heading_paragraph(doc, '第十条 其他', font_size=14, space_before=12, space_after=6)

    article10_items = [
        ('10.1', '本合同自双方签字并盖章之日起生效。'),
        ('10.2', '附件一为本合同不可分割部分，与本合同具有同等法律效力。'),
        ('10.3', '本合同一式贰份，甲乙双方各执壹份，具有同等法律效力。'),
        ('10.4', '本合同未尽事宜，双方可签订书面补充协议，补充协议与本合同具有同等法律效力。')
    ]

    for num, content in article10_items:
        p = doc.add_paragraph()
        p.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY
        p.paragraph_format.space_before = Pt(0)
        p.paragraph_format.space_after = Pt(6)
        p.paragraph_format.first_line_indent = Pt(22)
        run_num = p.add_run(num)
        set_run_font(run_num, '仿宋', 12, False)
        run_content = p.add_run(content)
        set_run_font(run_content, '仿宋', 12, False)

    # ===== 签署栏 =====
    add_heading_paragraph(doc, '（以下无正文）', font_size=12, bold=False, alignment=WD_ALIGN_PARAGRAPH.CENTER, space_before=20, space_after=20)

    # 创建签署表格
    table = doc.add_table(rows=2, cols=2)
    table.alignment = WD_TABLE_ALIGNMENT.CENTER

    # 第一行
    cell1 = table.cell(0, 0)
    cell1.text = ''
    p = cell1.paragraphs[0]
    run = p.add_run('甲方（盖章）：')
    set_run_font(run, '仿宋', 12, False)
    p = cell1.add_paragraph()
    run = p.add_run('法定代表人/授权代表签字：')
    set_run_font(run, '仿宋', 12, False)
    p = cell1.add_paragraph()
    run = p.add_run('日期：______年____月____日')
    set_run_font(run, '仿宋', 12, False)

    cell2 = table.cell(0, 1)
    cell2.text = ''
    p = cell2.paragraphs[0]
    run = p.add_run('乙方（盖章）：上海沃睿谷德科技有限公司')
    set_run_font(run, '仿宋', 12, False)
    p = cell2.add_paragraph()
    run = p.add_run('法定代表人/授权代表签字：')
    set_run_font(run, '仿宋', 12, False)
    p = cell2.add_paragraph()
    run = p.add_run('日期：______年____月____日')
    set_run_font(run, '仿宋', 12, False)

    # 第二行（空行用于调整布局）
    for i in range(2):
        table.cell(1, i).text = ''

    # ===== 附件一 =====
    doc.add_page_break()
    add_title_paragraph(doc, '附件一：大模型全栈技能进阶培训大纲', font_size=16, bold=True, space_after=10)

    appendix_intro = '本附件为《培训服务合同》不可分割组成部分，与合同正文具有同等法律效力。'
    add_body_paragraph(doc, appendix_intro, first_line_indent=24)

    # 培训总览
    add_heading_paragraph(doc, '培训总览', font_size=14, space_before=12, space_after=6)

    overview_items = [
        '・培训目标：帮助学员掌握大模型提示词工程、智能Agent搭建、软件开发集成、部署运维、测试优化、规则配置与Skill开发全流程技能，具备独立落地大模型应用的实战能力',
        '・培训对象：运维人员、技术人员',
        '・培训时长：每次课3小时（含理论讲解1小时、实操演练1小时、答疑复盘1小时），共计15小时',
        '・培训形式：线下课程 + 案例演示 + 分组实操 + 课后作业 + 阶段性考核'
    ]
    for item in overview_items:
        p = doc.add_paragraph()
        p.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY
        p.paragraph_format.space_before = Pt(0)
        p.paragraph_format.space_after = Pt(3)
        p.paragraph_format.first_line_indent = Pt(0)
        run = p.add_run(item)
        set_run_font(run, '仿宋', 12, False)

    # ===== 第1次课 =====
    add_heading_paragraph(doc, '第1次课：大模型基础与Prompt提示词工程', font_size=13, space_before=12, space_after=6)

    p = doc.add_paragraph()
    p.paragraph_format.space_before = Pt(0)
    p.paragraph_format.space_after = Pt(3)
    run = p.add_run('培训目标')
    set_run_font(run, '黑体', 12, True)

    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY
    p.paragraph_format.space_before = Pt(0)
    p.paragraph_format.space_after = Pt(6)
    p.paragraph_format.first_line_indent = Pt(22)
    run = p.add_run('吃透大模型底层逻辑，掌握标准化、高可用Prompt编写技巧，摆脱无效提问，实现精准指令输出，适配各类业务场景需求。')
    set_run_font(run, '仿宋', 12, False)

    p = doc.add_paragraph()
    p.paragraph_format.space_before = Pt(0)
    p.paragraph_format.space_after = Pt(3)
    run = p.add_run('核心内容模块')
    set_run_font(run, '黑体', 12, True)

    module1_items = [
        '大模型基础认知（1小时）',
        '  ￮ 通用大模型、垂直大模型核心差异与选型逻辑',
        '  ￮ 大模型能力边界、hallucination（幻觉）成因与规避思路',
        '  ￮ Prompt工程在大模型应用中的核心价值与定位',
        'Prompt基础语法与设计原则（1小时）',
        '  ￮ 指令四要素：角色定义、任务描述、约束条件、输出格式',
        '  ￮ 零样本、少样本、思维链（CoT）、自一致性等经典Prompt范式',
        '  ￮ 反Prompt、提示词注入风险与防护技巧',
        '业务场景Prompt实战演练（1小时）',
        '  ￮ 代码生成、文档撰写、数据解析、需求分析场景Prompt模板搭建',
        '  ￮ Prompt优化迭代：从模糊指令到精准输出的调试方法',
        '  ￮ 常见Prompt踩坑案例复盘与整改'
    ]
    for item in module1_items:
        p = doc.add_paragraph()
        p.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY
        p.paragraph_format.space_before = Pt(0)
        p.paragraph_format.space_after = Pt(2)
        p.paragraph_format.first_line_indent = Pt(0)
        run = p.add_run(item)
        if item.startswith('  ￮'):
            set_run_font(run, '仿宋', 12, False)
        else:
            set_run_font(run, '仿宋', 12, True)

    p = doc.add_paragraph()
    p.paragraph_format.space_before = Pt(6)
    p.paragraph_format.space_after = Pt(3)
    run = p.add_run('课后任务')
    set_run_font(run, '黑体', 12, True)

    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY
    p.paragraph_format.space_before = Pt(0)
    p.paragraph_format.space_after = Pt(3)
    p.paragraph_format.first_line_indent = Pt(22)
    run = p.add_run('针对自身业务场景，编写3套可直接复用的标准化Prompt，提交优化前后效果对比报告')
    set_run_font(run, '仿宋', 12, False)

    p = doc.add_paragraph()
    p.paragraph_format.space_before = Pt(0)
    p.paragraph_format.space_after = Pt(3)
    run = p.add_run('考核要点')
    set_run_font(run, '黑体', 12, True)

    p = doc.add_paragraph()
    p.paragraph_format.space_before = Pt(0)
    p.paragraph_format.space_after = Pt(6)
    p.paragraph_format.first_line_indent = Pt(22)
    run = p.add_run('Prompt完整性、输出精准度、场景适配性')
    set_run_font(run, '仿宋', 12, False)

    # ===== 第2次课 =====
    add_heading_paragraph(doc, '第2次课：智能Agent核心原理与Skill开发', font_size=13, space_before=12, space_after=6)

    p = doc.add_paragraph()
    p.paragraph_format.space_before = Pt(0)
    p.paragraph_format.space_after = Pt(3)
    run = p.add_run('培训目标')
    set_run_font(run, '黑体', 12, True)

    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY
    p.paragraph_format.space_before = Pt(0)
    p.paragraph_format.space_after = Pt(6)
    p.paragraph_format.first_line_indent = Pt(22)
    run = p.add_run('理解智能Agent架构逻辑，掌握Skill开发规范、工具调用流程，实现简单Agent的模块化设计与功能落地。')
    set_run_font(run, '仿宋', 12, False)

    p = doc.add_paragraph()
    p.paragraph_format.space_before = Pt(0)
    p.paragraph_format.space_after = Pt(3)
    run = p.add_run('核心内容模块')
    set_run_font(run, '黑体', 12, True)

    module2_items = [
        '智能Agent基础架构（1小时）',
        '  ￮ Agent核心组件：感知、决策、执行、记忆、反馈闭环',
        '  ￮ 单Agent与多Agent协作模式、适用场景对比',
        '  ￮ 主流Agent框架（LangChain、AutoGPT、MetaGPT）入门解析',
        'Skill开发全流程（1小时）',
        '  ￮ Skill定义、分类与业务价值（工具型Skill、逻辑型Skill、交互型Skill）',
        '  ￮ Skill开发规范：入参设计、出参约束、异常处理、版本管控',
        '  ￮ Prompt与Skill联动：让Agent精准调用对应技能完成复杂任务',
        'Agent+Skill实操搭建（1小时）',
        '  ￮ 基于开源框架搭建简易任务执行Agent',
        '  ￮ 开发1-2个业务专属Skill（如数据查询、代码格式化、文档总结）',
        '  ￮ Agent任务调度与Skill调用调试'
    ]
    for item in module2_items:
        p = doc.add_paragraph()
        p.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY
        p.paragraph_format.space_before = Pt(0)
        p.paragraph_format.space_after = Pt(2)
        p.paragraph_format.first_line_indent = Pt(0)
        run = p.add_run(item)
        if item.startswith('  ￮'):
            set_run_font(run, '仿宋', 12, False)
        else:
            set_run_font(run, '仿宋', 12, True)

    p = doc.add_paragraph()
    p.paragraph_format.space_before = Pt(6)
    p.paragraph_format.space_after = Pt(3)
    run = p.add_run('课后任务')
    set_run_font(run, '黑体', 12, True)

    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY
    p.paragraph_format.space_before = Pt(0)
    p.paragraph_format.space_after = Pt(3)
    p.paragraph_format.first_line_indent = Pt(22)
    run = p.add_run('完善自研Skill功能，编写Skill使用文档，实现Agent自动调用Skill完成指定任务')
    set_run_font(run, '仿宋', 12, False)

    p = doc.add_paragraph()
    p.paragraph_format.space_before = Pt(0)
    p.paragraph_format.space_after = Pt(3)
    run = p.add_run('考核要点')
    set_run_font(run, '黑体', 12, True)

    p = doc.add_paragraph()
    p.paragraph_format.space_before = Pt(0)
    p.paragraph_format.space_after = Pt(6)
    p.paragraph_format.first_line_indent = Pt(22)
    run = p.add_run('Agent架构合理性、Skill功能完整性、调用流畅度')
    set_run_font(run, '仿宋', 12, False)

    # ===== 第3次课 =====
    add_heading_paragraph(doc, '第3次课：大模型应用软件开发与集成', font_size=13, space_before=12, space_after=6)

    p = doc.add_paragraph()
    p.paragraph_format.space_before = Pt(0)
    p.paragraph_format.space_after = Pt(3)
    run = p.add_run('培训目标')
    set_run_font(run, '黑体', 12, True)

    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY
    p.paragraph_format.space_before = Pt(0)
    p.paragraph_format.space_after = Pt(6)
    p.paragraph_format.first_line_indent = Pt(22)
    run = p.add_run('掌握大模型API对接、前后端集成、业务逻辑开发方法，实现Prompt、Agent、Skill与现有软件系统的无缝融合。')
    set_run_font(run, '仿宋', 12, False)

    p = doc.add_paragraph()
    p.paragraph_format.space_before = Pt(0)
    p.paragraph_format.space_after = Pt(3)
    run = p.add_run('核心内容模块')
    set_run_font(run, '黑体', 12, True)

    module3_items = [
        '大模型API对接基础（1小时）',
        '  ￮ 主流大模型API（OpenAI、GLM、通义千问、开源LLM）调用规范',
        '  ￮ API密钥管理、请求参数配置、响应数据解析',
        '  ￮ 接口限流、重试机制、异常捕获代码实现',
        '大模型应用软件开发流程（1小时）',
        '  ￮ 需求拆解：从业务场景到软件功能模块设计，规范文档驱动开发',
        '  ￮ Prompt工程与代码结合：动态生成Prompt、批量指令优化',
        '  ￮ Agent模块嵌入：将自研Agent集成到业务系统',
        '  ￮ 代码规范：可读性、可维护性、扩展性要求',
        '实战集成演练（1小时）',
        '  ￮ 基于Python/Java实现大模型接口对接Demo',
        '  ￮ 集成Agent与Skill模块，实现端到端业务流程',
        '  ￮ 本地调试与bug排查技巧'
    ]
    for item in module3_items:
        p = doc.add_paragraph()
        p.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY
        p.paragraph_format.space_before = Pt(0)
        p.paragraph_format.space_after = Pt(2)
        p.paragraph_format.first_line_indent = Pt(0)
        run = p.add_run(item)
        if item.startswith('  ￮'):
            set_run_font(run, '仿宋', 12, False)
        else:
            set_run_font(run, '仿宋', 12, True)

    p = doc.add_paragraph()
    p.paragraph_format.space_before = Pt(6)
    p.paragraph_format.space_after = Pt(3)
    run = p.add_run('课后任务')
    set_run_font(run, '黑体', 12, True)

    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY
    p.paragraph_format.space_before = Pt(0)
    p.paragraph_format.space_after = Pt(3)
    p.paragraph_format.first_line_indent = Pt(22)
    run = p.add_run('完成简易大模型应用开发，实现API调用、Agent调度、Skill执行全流程代码，提交可运行源码')
    set_run_font(run, '仿宋', 12, False)

    p = doc.add_paragraph()
    p.paragraph_format.space_before = Pt(0)
    p.paragraph_format.space_after = Pt(3)
    run = p.add_run('考核要点')
    set_run_font(run, '黑体', 12, True)

    p = doc.add_paragraph()
    p.paragraph_format.space_before = Pt(0)
    p.paragraph_format.space_after = Pt(6)
    p.paragraph_format.first_line_indent = Pt(22)
    run = p.add_run('代码规范性、接口连通性、功能完整性、bug率')
    set_run_font(run, '仿宋', 12, False)

    # ===== 第4次课 =====
    add_heading_paragraph(doc, '第4次课：大模型应用部署与规则配置', font_size=13, space_before=12, space_after=6)

    p = doc.add_paragraph()
    p.paragraph_format.space_before = Pt(0)
    p.paragraph_format.space_after = Pt(3)
    run = p.add_run('培训目标')
    set_run_font(run, '黑体', 12, True)

    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY
    p.paragraph_format.space_before = Pt(0)
    p.paragraph_format.space_after = Pt(6)
    p.paragraph_format.first_line_indent = Pt(22)
    run = p.add_run('掌握大模型应用本地/云端部署方法、环境配置、规则引擎搭建，保障应用稳定运行、合规可控。')
    set_run_font(run, '仿宋', 12, False)

    p = doc.add_paragraph()
    p.paragraph_format.space_before = Pt(0)
    p.paragraph_format.space_after = Pt(3)
    run = p.add_run('核心内容模块')
    set_run_font(run, '黑体', 12, True)

    module4_items = [
        '大模型应用部署方案（1小时）',
        '  ￮ 部署环境选型：本地服务器、云服务器、容器化部署（Docker）',
        '  ￮ Docker打包、镜像制作、容器编排基础',
        '  ￮ 开源大模型本地部署（轻量化LLM）与API封装',
        '规则配置与管控（1小时）',
        '  ￮ 大模型应用合规规则：内容安全、隐私保护、敏感词过滤',
        '  ￮ 业务规则配置：权限管控、任务优先级、调用频次限制',
        '  ￮ 规则引擎搭建：动态调整规则、实时监控规则执行效果',
        '部署实操与运维基础（1小时）',
        '  ￮ 基于Docker完成自研大模型应用部署',
        '  ￮ 环境变量配置、日志查看、服务启停运维操作',
        '  ￮ 部署常见问题排查：端口冲突、依赖缺失、服务宕机解决方案'
    ]
    for item in module4_items:
        p = doc.add_paragraph()
        p.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY
        p.paragraph_format.space_before = Pt(0)
        p.paragraph_format.space_after = Pt(2)
        p.paragraph_format.first_line_indent = Pt(0)
        run = p.add_run(item)
        if item.startswith('  ￮'):
            set_run_font(run, '仿宋', 12, False)
        else:
            set_run_font(run, '仿宋', 12, True)

    p = doc.add_paragraph()
    p.paragraph_format.space_before = Pt(6)
    p.paragraph_format.space_after = Pt(3)
    run = p.add_run('课后任务')
    set_run_font(run, '黑体', 12, True)

    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY
    p.paragraph_format.space_before = Pt(0)
    p.paragraph_format.space_after = Pt(3)
    p.paragraph_format.first_line_indent = Pt(22)
    run = p.add_run('完成自研应用的容器化部署，配置基础合规与业务规则，提交部署日志与运行截图')
    set_run_font(run, '仿宋', 12, False)

    p = doc.add_paragraph()
    p.paragraph_format.space_before = Pt(0)
    p.paragraph_format.space_after = Pt(3)
    run = p.add_run('考核要点')
    set_run_font(run, '黑体', 12, True)

    p = doc.add_paragraph()
    p.paragraph_format.space_before = Pt(0)
    p.paragraph_format.space_after = Pt(6)
    p.paragraph_format.first_line_indent = Pt(22)
    run = p.add_run('部署成功率、规则配置合理性、服务稳定性、运维操作规范性')
    set_run_font(run, '仿宋', 12, False)

    # ===== 第5次课 =====
    add_heading_paragraph(doc, '第5次课：大模型应用测试优化与全流程复盘', font_size=13, space_before=12, space_after=6)

    p = doc.add_paragraph()
    p.paragraph_format.space_before = Pt(0)
    p.paragraph_format.space_after = Pt(3)
    run = p.add_run('培训目标')
    set_run_font(run, '黑体', 12, True)

    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY
    p.paragraph_format.space_before = Pt(0)
    p.paragraph_format.space_after = Pt(6)
    p.paragraph_format.first_line_indent = Pt(22)
    run = p.add_run('掌握大模型应用全维度测试方法，定位性能瓶颈、功能缺陷，完成全流程复盘与优化迭代，具备项目验收能力。')
    set_run_font(run, '仿宋', 12, False)

    p = doc.add_paragraph()
    p.paragraph_format.space_before = Pt(0)
    p.paragraph_format.space_after = Pt(3)
    run = p.add_run('核心内容模块')
    set_run_font(run, '黑体', 12, True)

    module5_items = [
        '大模型应用测试体系（1小时）',
        '  ￮ 功能测试：Prompt输出、Agent调度、Skill执行、接口调用校验',
        '  ￮ 性能测试：响应速度、并发量、资源占用率检测',
        '  ￮ 安全测试：提示词注入、数据泄露、规则绕过风险排查',
        '  ￮ 效果测试：大模型输出准确率、hallucination率、用户满意度评估',
        '问题定位与优化迭代（1小时）',
        '  ￮ 测试报告撰写：缺陷分类、优先级判定、整改建议',
        '  ￮ Prompt深度优化：提升输出精准度、降低幻觉率',
        '  ￮ Agent与Skill优化：提升执行效率、减少冗余步骤',
        '  ￮ 部署与代码优化：降低资源占用、提升并发能力',
        '全流程复盘与项目验收（1小时）',
        '  ￮ 5次培训核心知识点串联复盘',
        '  ￮ 学员项目成果展示与互评',
        '  ￮ 实战问题集中答疑、后续学习路径规划',
        '  ￮ 培训结业考核与成果验收'
    ]
    for item in module5_items:
        p = doc.add_paragraph()
        p.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY
        p.paragraph_format.space_before = Pt(0)
        p.paragraph_format.space_after = Pt(2)
        p.paragraph_format.first_line_indent = Pt(0)
        run = p.add_run(item)
        if item.startswith('  ￮'):
            set_run_font(run, '仿宋', 12, False)
        else:
            set_run_font(run, '仿宋', 12, True)

    p = doc.add_paragraph()
    p.paragraph_format.space_before = Pt(6)
    p.paragraph_format.space_after = Pt(3)
    run = p.add_run('课后任务')
    set_run_font(run, '黑体', 12, True)

    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY
    p.paragraph_format.space_before = Pt(0)
    p.paragraph_format.space_after = Pt(3)
    p.paragraph_format.first_line_indent = Pt(22)
    run = p.add_run('完成自研大模型应用全流程测试，撰写优化方案与最终项目报告，完成项目验收')
    set_run_font(run, '仿宋', 12, False)

    p = doc.add_paragraph()
    p.paragraph_format.space_before = Pt(0)
    p.paragraph_format.space_after = Pt(3)
    run = p.add_run('考核要点')
    set_run_font(run, '黑体', 12, True)

    p = doc.add_paragraph()
    p.paragraph_format.space_before = Pt(0)
    p.paragraph_format.space_after = Pt(6)
    p.paragraph_format.first_line_indent = Pt(22)
    run = p.add_run('测试全面性、问题整改效果、项目完整性、知识点掌握程度')
    set_run_font(run, '仿宋', 12, False)

    # ===== 培训配套保障 =====
    add_heading_paragraph(doc, '培训配套保障', font_size=13, space_before=12, space_after=6)

    guarantee_items = [
        '・提供全套课件、实操源码、模板工具、参考案例',
        '・建立课后答疑群，实时解决实操问题',
        '・阶段性作业批改与针对性指导，保障学习效果',
        '・可根据学员业务场景，微调案例与实操环节，贴合实际工作'
    ]
    for item in guarantee_items:
        p = doc.add_paragraph()
        p.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY
        p.paragraph_format.space_before = Pt(0)
        p.paragraph_format.space_after = Pt(3)
        p.paragraph_format.first_line_indent = Pt(0)
        run = p.add_run(item)
        set_run_font(run, '仿宋', 12, False)

    # 保存文档
    output_path = '/Users/wangwei/claw/WoAgent/培训服务合同_修订版.docx'
    doc.save(output_path)
    print(f'合同文档已生成：{output_path}')
    return output_path


if __name__ == '__main__':
    create_contract()
