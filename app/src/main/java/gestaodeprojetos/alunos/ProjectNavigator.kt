package gestaodeprojetos.alunos

import gestaodeprojetos.alunos.model.Project

interface ProjectNavigator {
    fun openHome()
    fun openForm()
    fun openDetail(project: Project)
    fun goBack()
}
