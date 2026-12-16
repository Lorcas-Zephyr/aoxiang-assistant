import { Want } from '@kit.AbilityKit'
import { preferences } from '@kit.ArkData'
import { FormExtensionAbility, formBindingData, formInfo, formProvider } from '@kit.FormKit'
import { cardData } from './cards'

export default class CampusFormAbility extends FormExtensionAbility {
  private store(): preferences.Preferences {
    return preferences.getPreferencesSync(this.context, { name: 'ao_forms' })
  }

  onAddForm(want: Want): formBindingData.FormBindingData {
    const id = String(want.parameters?.[formInfo.FormParam.IDENTITY_KEY] ?? '')
    const name = String(want.parameters?.[formInfo.FormParam.NAME_KEY] ?? 'Overview')
    const store = this.store()
    if (id) {
      store.putSync('form-' + id, name)
      store.flush().catch(() => {})
    }
    return cardData(store, id)
  }

  onUpdateForm(id: string): void {
    formProvider.updateForm(id, cardData(this.store(), id)).catch(() => {})
  }

  onRemoveForm(id: string): void {
    const store = this.store()
    store.deleteSync('form-' + id)
    store.flush().catch(() => {})
  }
}
