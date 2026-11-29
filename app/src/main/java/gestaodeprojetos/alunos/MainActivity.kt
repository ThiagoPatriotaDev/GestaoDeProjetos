package gestaodeprojetos.alunos

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.FragmentManager
import gestaodeprojetos.alunos.model.Project

class MainActivity : AppCompatActivity(), ProjectNavigator {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(R.id.mainNavHost, HomeFragment())
                .commit()
        }
    }

    override fun openHome() {
        supportFragmentManager.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE)
    }

    override fun openForm() {
        supportFragmentManager.beginTransaction()
            .setCustomAnimations(
                android.R.anim.fade_in,
                android.R.anim.fade_out,
                android.R.anim.fade_in,
                android.R.anim.fade_out
            )
            .replace(R.id.mainNavHost, FormFragment())
            .addToBackStack("FORM")
            .commit()
    }

    override fun openDetail(project: Project) {
        supportFragmentManager.beginTransaction()
            .setCustomAnimations(
                android.R.anim.fade_in,
                android.R.anim.fade_out,
                android.R.anim.fade_in,
                android.R.anim.fade_out
            )
            .replace(R.id.mainNavHost, DetailFragment.newInstance(project))
            .addToBackStack("DETAIL")
            .commit()
    }

    override fun goBack() {
        onBackPressedDispatcher.onBackPressed()
    }
}
