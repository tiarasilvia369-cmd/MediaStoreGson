package id.ac.polbeng.tiarasilvia.mediastoregson.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.Observer
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.snackbar.Snackbar
import id.ac.polbeng.tiarasilvia.mediastoregson.R
import id.ac.polbeng.tiarasilvia.mediastoregson.data.User
import id.ac.polbeng.tiarasilvia.mediastoregson.data.UserRepository
import id.ac.polbeng.tiarasilvia.mediastoregson.databinding.ActivityMainBinding
import id.ac.polbeng.tiarasilvia.mediastoregson.helpers.Config
import id.ac.polbeng.tiarasilvia.mediastoregson.viewmodel.UserViewModel
import id.ac.polbeng.tiarasilvia.mediastoregson.viewmodel.UserViewModelFactory

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var userAdapter: UserAdapter
    private var selectedUser: User? = null

    private val viewModel: UserViewModel by viewModels {
        UserViewModelFactory(UserRepository(applicationContext))
    }

    private val exportLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        uri?.let {
            viewModel.exportToUri(it)
            Toast.makeText(this, "Data berhasil diekspor", Toast.LENGTH_SHORT).show()
        }
    }

    private val importLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            showImportDialog(it)
        }
    }

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions.entries.all { it.value }
        if (granted) {
            viewModel.loadUsers()
        } else {
            Toast.makeText(this, "Izin penyimpanan tidak diberikan", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupRecyclerView()
        setupListeners()
        observeViewModel()
        checkPermissionsAndLoad()
    }

    private fun setupRecyclerView() {
        userAdapter = UserAdapter(
            onEdit = { user ->
                selectedUser = user
                binding.etId.setText(user.id)
                binding.etName.setText(user.name)
                binding.etEmail.setText(user.email)
                binding.btnAdd.text = getString(R.string.update)
            },
            onDelete = { user ->
                showDeleteConfirmationDialog(user)
            }
        )
        binding.recyclerView.layoutManager = LinearLayoutManager(this)
        binding.recyclerView.adapter = userAdapter
    }

    private fun setupListeners() {
        binding.btnAdd.setOnClickListener {
            val name = binding.etName.text.toString().trim()
            val email = binding.etEmail.text.toString().trim()

            if (name.isEmpty() || email.isEmpty()) {
                Toast.makeText(this, "Nama dan Email tidak boleh kosong", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val user = if (selectedUser != null) {
                User(id = selectedUser!!.id, name = name, email = email)
            } else {
                User(name = name, email = email)
            }

            viewModel.addOrUpdate(user)
            resetForm()
            Toast.makeText(this, "Data berhasil disimpan", Toast.LENGTH_SHORT).show()
        }

        binding.btnExport.setOnClickListener {
            exportLauncher.launch(Config.FILE_NAME)
        }

        binding.btnImport.setOnClickListener {
            importLauncher.launch(arrayOf("application/json", "*/*"))
        }
    }

    private fun observeViewModel() {
        viewModel.users.observe(this, Observer { users ->
            userAdapter.submitList(users)
        })
    }

    private fun showDeleteConfirmationDialog(user: User) {
        AlertDialog.Builder(this)
            .setTitle("Hapus Data")
            .setMessage("Yakin ingin menghapus user dengan id: ${user.id}?")
            .setPositiveButton("Ya") { _, _ ->
                viewModel.deleteUser(user)
                showUndoSnackbar()
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun showUndoSnackbar() {
        Snackbar.make(binding.main, "Data berhasil dihapus", Snackbar.LENGTH_LONG)
            .setAction("UNDO") {
                viewModel.undoDelete()
            }.show()
    }

    private fun showImportDialog(uri: android.net.Uri) {
        val options = arrayOf("Replace", "Merge")
        AlertDialog.Builder(this)
            .setTitle("Import Data\nPilih metode import:")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> {
                        viewModel.importFromUri(uri)
                        Toast.makeText(this, "Replace berhasil", Toast.LENGTH_SHORT).show()
                    }
                    1 -> {
                        viewModel.mergeImport(uri)
                        Toast.makeText(this, "Merge berhasil", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun resetForm() {
        selectedUser = null
        binding.etId.setText("")
        binding.etName.setText("")
        binding.etEmail.setText("")
        binding.btnAdd.text = getString(R.string.add)
    }

    private fun checkPermissionsAndLoad() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            val permissions = arrayOf(
                Manifest.permission.READ_EXTERNAL_STORAGE,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            )
            val notGranted = permissions.filter {
                ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
            }
            if (notGranted.isNotEmpty()) {
                requestPermissionLauncher.launch(notGranted.toTypedArray())
            } else {
                viewModel.loadUsers()
            }
        } else {
            viewModel.loadUsers()
        }
    }
}