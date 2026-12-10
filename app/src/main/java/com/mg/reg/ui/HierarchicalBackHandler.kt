package com.mg.reg.ui

interface HierarchicalBackHandler {
    /**
     * يعالج الرجوع الهرمي داخل الواجهة الحالية.
     * يعيد true إذا تم الرجوع لمستوى أعلى داخل نفس القسم،
     * ويعيد false إذا كان المستخدم في أعلى مستوى في القسم للعودة إلى الواجهة الرئيسية.
     */
    fun handleHierarchicalBack(): Boolean
}
