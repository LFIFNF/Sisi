from pathlib import Path
ps_p = Path(r"E:\sisi\app\src\main\java\app\sishi\ui\projects\ProjectsScreen.kt")
ps = ps_p.read_text(encoding="utf-8")
# Fix premature Column close
old = """            }
        }
    }

        } else {
            LazyColumn("""
new = """            }
        }
        } else {
            LazyColumn("""
if old not in ps:
    raise SystemExit("structure marker not found")
ps = ps.replace(old, new, 1)

# After repeat branch closes, ensure Column closes before menu
old2 = """            }
        }

    // 长按动作菜单"""
new2 = """            }
        }
    }

    // 长按动作菜单"""
if old2 not in ps:
    # try alternate comment
    old2 = """            }
        }

    vm.menuTarget?.let"""
    new2 = """            }
        }
    }

    vm.menuTarget?.let"""
if old2 not in ps:
    raise SystemExit("close column marker not found")
ps = ps.replace(old2, new2, 1)
ps_p.write_text(ps, encoding="utf-8")
print("structure fixed", ps.count("{")-ps.count("}"))

# Fix repository write -> look at addArrangement pattern
repo_p = Path(r"E:\sisi\app\src\main\java\app\sishi\data\repo\SishiRepository.kt")
repo = repo_p.read_text(encoding="utf-8")
# find addArrangement
i = repo.find("suspend fun addArrangement")
print(repo[i:i+350])
